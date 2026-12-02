param(
    [string]$TomcatHome = $(if ($env:CATALINA_HOME) { $env:CATALINA_HOME } else { "C:\tools\apache-tomcat-9.0.124" })
)

$ErrorActionPreference = "Stop"
if ([string]::IsNullOrWhiteSpace($env:JAVA_HOME)) {
    if (Test-Path "C:\Program Files\Java\jdk-17\bin\javac.exe") {
        $env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
    } else {
        $javacCmd = Get-Command javac -ErrorAction SilentlyContinue
        if ($javacCmd) {
            $env:JAVA_HOME = Split-Path (Split-Path $javacCmd.Source -Parent) -Parent
        }
    }
}
if (-not (Test-Path $TomcatHome)) {
    throw "Tomcat 9 directory not found at '$TomcatHome'."
}

$env:CATALINA_HOME = $TomcatHome
$env:CATALINA_BASE = $TomcatHome
& (Join-Path $TomcatHome "bin\shutdown.bat")
