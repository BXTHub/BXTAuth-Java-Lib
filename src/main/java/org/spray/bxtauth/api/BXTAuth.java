package org.spray.bxtauth.api;

import org.apache.http.conn.DnsResolver;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.json.JSONArray;
import org.json.JSONObject;
import org.spray.bxtauth.user.UserData;
import org.spray.bxtauth.util.HWID;

import com.mashape.unirest.http.HttpResponse;
import com.mashape.unirest.http.Unirest;
import com.mashape.unirest.http.exceptions.UnirestException;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;

public class BXTAuth {

	public final String appname;
	public final String ownerid;
	public final String version;
	public final String url;

	protected String sessionid;
	protected boolean initialized;

	protected UserData userData;

	private static final ConcurrentHashMap<String, InetAddress[]> CLOUDFLARE_DNS_CACHE = new ConcurrentHashMap<>();

	public BXTAuth(String appname, String ownerid, String version, String url) {
		this.appname = appname;
		this.ownerid = ownerid;
		this.version = version;
		this.url = (url == null || url.isEmpty()) ? "https://bxthub.com/bxt-auth/api/1.2/" : url;
	}

	public UserData getUserData() {
		return userData;
	}

	private static InetAddress[] resolveViaCloudflareDns(String host) {
		InetAddress[] cached = CLOUDFLARE_DNS_CACHE.get(host);
		if (cached != null) return cached;
		String[] dnsServers = new String[] { "1.1.1.1", "1.0.0.1" };
		for (String dnsIp : dnsServers) {
			try {
				String queryUrl = "https://" + dnsIp + "/dns-query?name=" + URLEncoder.encode(host, "UTF-8") + "&type=A";
				HttpURLConnection conn = (HttpURLConnection) new URL(queryUrl).openConnection();
				conn.setRequestMethod("GET");
				conn.setRequestProperty("Accept", "application/dns-json");
				conn.setConnectTimeout(4000);
				conn.setReadTimeout(4000);
				if (conn.getResponseCode() == 200) {
					StringBuilder sb = new StringBuilder();
					try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
						String line;
						while ((line = br.readLine()) != null) sb.append(line);
					}
					JSONObject json = new JSONObject(sb.toString());
					JSONArray answers = json.optJSONArray("Answer");
					if (answers != null) {
						java.util.List<InetAddress> ipList = new java.util.ArrayList<>();
						for (int i = 0; i < answers.length(); i++) {
							JSONObject ans = answers.getJSONObject(i);
							if (ans.optInt("type") == 1 && ans.has("data")) {
								ipList.add(InetAddress.getByName(ans.getString("data")));
							}
						}
						if (!ipList.isEmpty()) {
							InetAddress[] result = ipList.toArray(new InetAddress[0]);
							CLOUDFLARE_DNS_CACHE.put(host, result);
							return result;
						}
					}
				}
			} catch (Exception ignored) {
			}
		}
		return null;
	}

	static {
		try {
			DnsResolver cloudflareDnsResolver = new DnsResolver() {
				@Override
				public InetAddress[] resolve(String host) throws UnknownHostException {
					if ("bxthub.com".equalsIgnoreCase(host)) {
						InetAddress[] resolved = resolveViaCloudflareDns(host);
						if (resolved != null && resolved.length > 0) {
							return resolved;
						}
					}
					return InetAddress.getAllByName(host);
				}
			};
			CloseableHttpClient httpclient = HttpClients.custom()
					.setDnsResolver(cloudflareDnsResolver)
					.build();
			Unirest.setHttpClient(httpclient);
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	public void init() {
		HttpResponse<String> response;
		try {
			response = Unirest.post(url).field("type", "init").field("ver", version).field("name", appname)
					.field("ownerid", ownerid).asString();

			System.out.println(response.getBody());
			try {
				JSONObject responseJSON = new JSONObject(response.getBody());

				if (response.getBody().equalsIgnoreCase("BXTAuth_Invalid")) {
					// Calling the method with a disabled connection
					// System.exit(0);
					System.out.println("invalid");
				}

				if (responseJSON.getBoolean("success")) {
					sessionid = responseJSON.getString("sessionid");
					initialized = true;
					System.out.println("Session ID: " + responseJSON.getString("sessionid"));

				} else if (responseJSON.getString("message").equalsIgnoreCase("invalidver")) {
					// Calling the method with a disabled version
					// System.out.println(reponseJSON.getString("download"));

				} else {
					System.out.println(responseJSON.getString("message"));
					// System.exit(0);
				}

			} catch (Exception e) {

			}
		} catch (UnirestException e) {
			e.printStackTrace();
		}
	}

	public void login(String username, String password) {
		if (!initialized) {
			System.out.println("\n\n Please initzalize first");
			return;
		}

		HttpResponse<String> response;
		try {
			String hwid = HWID.getHWID();

			response = Unirest.post(url).field("type", "login").field("username", username).field("pass", password)
					.field("hwid", hwid).field("sessionid", sessionid).field("name", appname).field("ownerid", ownerid)
					.asString();

			try {
				JSONObject responseJSON = new JSONObject(response.getBody());

				if (!responseJSON.getBoolean("success")) {
					System.out.println("Error");
					// System.exit(0);
				} else {
					userData = new UserData(responseJSON);

					// optional success msg
				}

			} catch (Exception e) {

			}
		} catch (UnirestException e) {
			e.printStackTrace();
		}
	}

	public void upgrade(String username, String key) {
		if (!initialized) {
			System.out.println("\n\n Please initzalize first");
			return;
		}

		HttpResponse<String> response;
		try {
			String hwid = HWID.getHWID();

			response = Unirest.post(url).field("type", "upgrade").field("username", username).field("key", key)
					.field("hwid", hwid).field("sessionid", sessionid).field("name", appname).field("ownerid", ownerid)
					.asString();

			try {
				JSONObject responseJSON = new JSONObject(response.getBody());

				if (!responseJSON.getBoolean("success")) {
					System.out.println("Error");
					// System.exit(0);
				} else {

					// optional success msg
				}

			} catch (Exception e) {

			}
		} catch (UnirestException e) {
			e.printStackTrace();
		}
	}

	public void license(String key) {
		if (!initialized) {
			System.out.println("\n\n Please initzalize first");
			return;
		}

		HttpResponse<String> response;
		try {
			String hwid = HWID.getHWID();

			response = Unirest.post(url).field("type", "license").field("key", key).field("hwid", hwid)
					.field("sessionid", sessionid).field("name", appname).field("ownerid", ownerid).asString();

			try {
				JSONObject responseJSON = new JSONObject(response.getBody());

				if (!responseJSON.getBoolean("success")) {
					System.out.println("the license does not exist");
					// System.exit(0);
				} else {
					userData = new UserData(responseJSON);
					
					// optional success msg
				}

			} catch (Exception e) {

			}
		} catch (UnirestException e) {
			e.printStackTrace();
		}
	}

	public void ban() {
		if (!initialized) {
			System.out.println("\n\n Please initzalize first");
			return;
		}

		HttpResponse<String> response;
		try {
			String hwid = HWID.getHWID();

			response = Unirest.post(url).field("type", "ban").field("sessionid", sessionid).field("name", appname)
					.field("ownerid", ownerid).asString();

			try {
				JSONObject responseJSON = new JSONObject(response.getBody());

				if (!responseJSON.getBoolean("success")) {
					System.out.println("Error");
					// System.exit(0);
				} else {

					// optional success msg
				}

			} catch (Exception e) {

			}
		} catch (UnirestException e) {
			e.printStackTrace();
		}
	}

	public void webhook(String webid, String param) {
		if (!initialized) {
			System.out.println("\n\n Please initzalize first");
			return;
		}

		HttpResponse<String> response;
		try {
			String hwid = HWID.getHWID();

			response = Unirest.post(url).field("type", "webhook").field("webid", webid).field("params", param)
					.field("sessionid", sessionid).field("name", appname).field("ownerid", ownerid).asString();

			try {
				JSONObject responseJSON = new JSONObject(response.getBody());

				if (!responseJSON.getBoolean("success")) {
					System.out.println("Error");
					// System.exit(0);
				} else {

					// optional success msg
				}

			} catch (Exception e) {

			}
		} catch (UnirestException e) {
			e.printStackTrace();
		}
	}
}
