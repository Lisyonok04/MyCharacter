param([Parameter(Mandatory)][ValidateSet("start", "demo", "stop")][string]$Mode)

$ErrorActionPreference = "Stop"
Set-Location -LiteralPath (Split-Path -Parent $PSScriptRoot)
$compose = @("compose", "-p", "mcsecure", "-f", "docker-compose.yml")
$job = $compose + @("-f", "security/tools.yaml", "run", "--rm", "--no-deps", "-T")

function Invoke-DockerCommand {
    & docker @args
    if ($LASTEXITCODE -ne 0) { throw "Docker command failed. Check the output above." }
}

function Set-BrowserTrust {
    $cert = [Security.Cryptography.X509Certificates.X509Certificate2]::new(
        (Resolve-Path .secure/ca/browser.crt).Path)
    $store = [Security.Cryptography.X509Certificates.X509Store]::new("Root", "CurrentUser")
    try {
        $store.Open("ReadWrite")
        if (!$store.Certificates.Contains($cert)) {
            Write-Host "Trust the local MyCharacter browser CA above for this Windows user?"
            if ((Read-Host "Install in CurrentUser/Root [y/N]") -ne "y") {
                throw "Trust was not changed. See security/README.md."
            }
            $store.Add($cert)
            if (!$store.Certificates.Contains($cert)) { throw "Certificate was not installed." }
            Write-Host "Restart running browsers to pick up the new CA."
        }
    } finally {
        $store.Close()
    }
}

function Open-Page([string]$Url) {
    Write-Host $Url
    if ($env:MC_HEADLESS -ne "1") { Start-Process $Url }
}

if (!(Get-Command docker -ErrorAction SilentlyContinue)) { throw "Install Docker Desktop first." }
Invoke-DockerCommand compose version
Invoke-DockerCommand info | Out-Null
if ($Mode -eq "stop") {
    Invoke-DockerCommand @compose down
    exit 0
}

$curl = (Get-Command curl.exe -CommandType Application | Select-Object -First 1).Source
$volumes = Invoke-DockerCommand volume ls --quiet --filter label=com.docker.compose.project=mcsecure
if ($volumes -match "_(game|identity)-data$") {
    if (!(Test-Path .secure/secrets/db_admin -PathType Leaf) -or !(Test-Path .secure/secrets/kc_admin_db -PathType Leaf)) {
        throw "Existing databases found. Use the original checkout or restore its .secure directory."
    }
}
New-Item -ItemType Directory -Force -Path .secure | Out-Null
# Keep the host-side files private even where Linux chmod is ignored.
$sid = [Security.Principal.WindowsIdentity]::GetCurrent().User.Value
& icacls.exe .secure /inheritance:r /grant:r "*${sid}:(OI)(CI)F" "*S-1-5-18:(OI)(CI)F" | Out-Null
if ($LASTEXITCODE -ne 0) { throw "Could not protect .secure. Use a local NTFS directory." }
Invoke-DockerCommand @job bootstrap
if ($env:MC_HEADLESS -ne "1") { Set-BrowserTrust }

$options = @("-d", "--wait", "--wait-timeout", "300")
if ($Mode -eq "start" -or !(Invoke-DockerCommand image ls --quiet mcsecure-backend:local)) {
    $options += "--build"
}
if (Test-Path .secure/reload-required) { $options += "--force-recreate" }
Invoke-DockerCommand @compose up @options
if (Test-Path .secure/reload-required) { Remove-Item .secure/reload-required }

$app = "https://localhost:3443"
$login = "https://localhost:8443"
$grafana = "https://localhost:3444"
foreach ($url in "$app/", "$login/realms/mycharacter/.well-known/openid-configuration", "$grafana/api/health") {
    & $curl --noproxy localhost --cacert .secure/ca/browser.crt --retry 8 --retry-delay 2 --retry-connrefused `
        --max-time 8 -fsS -o NUL $url
    if ($LASTEXITCODE -ne 0) { throw "HTTPS readiness check failed: $url" }
}

if ($Mode -eq "demo") {
    Invoke-DockerCommand @job demo-account
    Invoke-DockerCommand @job demo-player
    Invoke-DockerCommand @compose exec -T prometheus sh /wait-metrics.sh
    Write-Host "Admin passwords: .secure/secrets/grafana_admin and .secure/secrets/keycloak_admin"
    Open-Page "$grafana/d/mc-security"
    Open-Page "$login/admin/"
}
Open-Page "$app/"
