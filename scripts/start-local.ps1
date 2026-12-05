param(
    [string]$TomcatHome = $(if ($env:CATALINA_HOME) { $env:CATALINA_HOME } else { "C:\tools\apache-tomcat-9.0.124" }),
    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path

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

# Load .env if present (never committed to Git)
$EnvFile = Join-Path $RepoRoot ".env"
if (Test-Path $EnvFile) {
    Get-Content $EnvFile | ForEach-Object {
        $line = $_.Trim()
        if ($line -and -not $line.StartsWith("#") -and $line.Contains("=")) {
            $idx = $line.IndexOf("=")
            $k = $line.Substring(0, $idx).Trim()
            $v = $line.Substring($idx + 1).Trim()
            if ([string]::IsNullOrEmpty([Environment]::GetEnvironmentVariable($k, "Process"))) {
                [Environment]::SetEnvironmentVariable($k, $v, "Process")
            }
        }
    }
}

if ([string]::IsNullOrWhiteSpace($env:WSC_DB_URL)) {
    $env:WSC_DB_URL = "jdbc:mysql://localhost:3306/wsc?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
}
if ([string]::IsNullOrWhiteSpace($env:WSC_DB_USER)) {
    $env:WSC_DB_USER = "wsc_app"
}
if ([string]::IsNullOrWhiteSpace($env:WSC_DB_PASSWORD)) {
    $sec = Read-Host "Enter MySQL password for $($env:WSC_DB_USER)" -AsSecureString
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
    try {
        $env:WSC_DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
    } finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)
    }
}

if (-not (Test-Path $TomcatHome)) {
    throw "Tomcat 9 directory not found at '$TomcatHome'. Set -TomcatHome or CATALINA_HOME."
}

if (-not $SkipBuild) {
    Write-Host "Building Wall Street Challenge WAR..."
    Push-Location $RepoRoot
    try {
        & (Join-Path $RepoRoot "mvnw.cmd") -B test package
        if ($LASTEXITCODE -ne 0) {
            throw "Maven build failed with exit code $LASTEXITCODE"
        }
    } finally {
        Pop-Location
    }
}

$WarSource = Join-Path $RepoRoot "target\wall-street-challenge-0.1.0-SNAPSHOT.war"
if (-not (Test-Path $WarSource)) {
    throw "Packaged WAR not found at $WarSource"
}

$WebappsDir = Join-Path $TomcatHome "webapps"
$TargetWar = Join-Path $WebappsDir "wall-street-challenge.war"
$ExplodedDir = Join-Path $WebappsDir "wall-street-challenge"

if (Test-Path $ExplodedDir) {
    Remove-Item $ExplodedDir -Recurse -Force
}
Copy-Item -Path $WarSource -Destination $TargetWar -Force

$env:CATALINA_HOME = $TomcatHome
$env:CATALINA_BASE = $TomcatHome

Write-Host "Starting Apache Tomcat 9 from $TomcatHome ..."
Start-Process -FilePath (Join-Path $TomcatHome "bin\startup.bat") -WorkingDirectory (Join-Path $TomcatHome "bin")
Write-Host "Open in browser: http://localhost:8080/wall-street-challenge/"
