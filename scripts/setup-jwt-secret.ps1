# Creates the secret keys the app needs, once, as Windows user environment variables.
# They are random and never written into the project, so they can never reach GitHub.
#   JWT_SECRET        signs login tokens
#   VAULT_MASTER_KEY  protects every file's encryption key.
#                     BACK THIS UP. If you lose it, uploaded files can never be decrypted.
$ErrorActionPreference = 'Stop'

function New-RandomKey([int]$byteCount) {
    $bytes = New-Object byte[] $byteCount
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    $rng.Dispose()
    return [Convert]::ToBase64String($bytes)
}

$keys = @{ 'JWT_SECRET' = 48; 'VAULT_MASTER_KEY' = 32 }
foreach ($name in $keys.Keys) {
    if ([Environment]::GetEnvironmentVariable($name, 'User')) {
        Write-Host "$name already exists. Nothing changed." -ForegroundColor Yellow
    } else {
        [Environment]::SetEnvironmentVariable($name, (New-RandomKey $keys[$name]), 'User')
        Write-Host "$name created." -ForegroundColor Green
    }
}

foreach ($name in 'DB_USERNAME', 'DB_PASSWORD') {
    if (-not [Environment]::GetEnvironmentVariable($name, 'User')) {
        Write-Host "WARNING: $name is not set. Add it as a user environment variable." -ForegroundColor Red
    }
}

Write-Host ''
Write-Host 'Now close VS Code completely and open it again so it sees the new variables.'
