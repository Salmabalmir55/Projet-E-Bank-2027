<#
  Importe le realm "ebank" (roles CLIENT/ADVISOR, client ebank-front, comptes de demo)
  dans Keycloak via l'API d'administration. A lancer apres "docker compose up -d".
  Idempotent: si le realm existe deja, il n'est pas recree.
#>
param([string]$KeycloakUrl = "http://localhost:8180")

$ErrorActionPreference = "Stop"
$realmFile = Join-Path $PSScriptRoot "ebank-realm.json"

$token = (Invoke-RestMethod -Method Post -Uri "$KeycloakUrl/realms/master/protocol/openid-connect/token" `
    -Body @{ grant_type = "password"; client_id = "admin-cli"; username = "admin"; password = "admin" }).access_token
$headers = @{ Authorization = "Bearer $token" }

try {
    Invoke-RestMethod -Uri "$KeycloakUrl/admin/realms/ebank" -Headers $headers | Out-Null
    Write-Host "Le realm 'ebank' existe deja: rien a faire."
} catch {
    Invoke-RestMethod -Method Post -Uri "$KeycloakUrl/admin/realms" -Headers $headers `
        -ContentType "application/json" -Body (Get-Content $realmFile -Raw -Encoding UTF8) | Out-Null
    Write-Host "Realm 'ebank' importe (client1/client123, client2/client123, conseiller1/conseiller123)."
}
