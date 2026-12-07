param([string]$OutDir = "$PSScriptRoot\out")
$ErrorActionPreference = "Stop"
$depsDir = "$PSScriptRoot\deps"
$clsDir  = "$PSScriptRoot\build\classes"
$fatDir  = "$PSScriptRoot\build\fat"
New-Item -ItemType Directory -Force -Path $OutDir, $depsDir, $clsDir, $fatDir | Out-Null

$jars = @(
    "https://repo1.maven.org/maven2/org/json/json/20210307/json-20210307.jar",
    "https://repo1.maven.org/maven2/com/mashape/unirest/unirest-java/1.4.9/unirest-java-1.4.9.jar",
    "https://repo1.maven.org/maven2/org/apache/httpcomponents/httpclient/4.5.13/httpclient-4.5.13.jar",
    "https://repo1.maven.org/maven2/org/apache/httpcomponents/httpcore/4.4.14/httpcore-4.4.14.jar",
    "https://repo1.maven.org/maven2/org/apache/httpcomponents/httpmime/4.5.13/httpmime-4.5.13.jar",
    "https://repo1.maven.org/maven2/org/apache/httpcomponents/httpasyncclient/4.1.4/httpasyncclient-4.1.4.jar",
    "https://repo1.maven.org/maven2/org/apache/httpcomponents/httpcore-nio/4.4.14/httpcore-nio-4.4.14.jar",
    "https://repo1.maven.org/maven2/commons-logging/commons-logging/1.2/commons-logging-1.2.jar",
    "https://repo1.maven.org/maven2/commons-codec/commons-codec/1.15/commons-codec-1.15.jar"
)
foreach ($u in $jars) {
    $dest = Join-Path $depsDir (Split-Path $u -Leaf)
    if (!(Test-Path $dest)) { Invoke-WebRequest -Uri $u -OutFile $dest -UseBasicParsing }
}

javac -cp "$depsDir\*" -d $clsDir `
    "$PSScriptRoot\src\main\java\org\spray\bxtauth\util\HWID.java" `
    "$PSScriptRoot\src\main\java\org\spray\bxtauth\user\UserData.java" `
    "$PSScriptRoot\src\main\java\org\spray\bxtauth\api\BXTAuth.java"
jar cf "$OutDir\BXTAuth.jar" -C $clsDir .

Remove-Item -Recurse -Force $fatDir -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $fatDir | Out-Null
Push-Location $fatDir
foreach ($j in Get-ChildItem "$depsDir\*.jar") { jar xf $j.FullName }
Remove-Item -Recurse -Force "$fatDir\META-INF\*.SF","$fatDir\META-INF\*.DSA","$fatDir\META-INF\*.RSA" -ErrorAction SilentlyContinue
Copy-Item -Recurse -Force "$clsDir\*" "$fatDir\"
jar cf "$OutDir\BXTAuth-all.jar" -C $fatDir .
Pop-Location
Write-Host "Built Java JARs into $OutDir"
