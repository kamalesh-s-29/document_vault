# Creates the JWT_SECRET user environment variable once. The secret is random and
# never written to any project file, so it can never be pushed to GitHub.
$ErrorActionPreference = 'Stop'

$existing = [Environment]::GetEnvironmentVariable('JWT_SECRET', 'User')
if ($existing) {
    Write-Host 'JWT_SECRET already exists. Nothing changed.' -ForegroundColor Yellow
} else {
    $bytes = New-Object byte[] 48
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    $rng.Dispose()
    $secret = [Convert]::ToBase64String($bytes)
    [Environment]::SetEnvironmentVariable('JWT_SECRET', $secret, 'User')
    Write-Host 'JWT_SECRET created.' -ForegroundColor Green
}

foreach ($name in 'DB_USERNAME', 'DB_PASSWORD') {
    if (-not [Environment]::GetEnvironmentVariable($name, 'User')) {
        Write-Host "WARNING: $name is not set. Add it as a user environment variable." -ForegroundColor Red
    }
}

Write-Host ''
Write-Host 'Now close VS Code completely and open it again so it sees the new variable.'
