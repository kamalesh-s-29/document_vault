# End-to-end check of the backend. Start the app first, then run from the project root:
#   powershell -ExecutionPolicy Bypass -File .\scripts\smoke-test.ps1
# Needs the verified test user (test@example.com / Strong@123) and Windows 10 or newer (curl.exe).
param(
    [string]$Base = 'http://localhost:8081',
    [string]$Email = 'test@example.com',
    [string]$Password = 'Strong@123'
)
$ErrorActionPreference = 'Stop'
$script:pass = 0
$script:fail = 0

function Check([string]$name, [bool]$ok) {
    if ($ok) { Write-Host "PASS  $name" -ForegroundColor Green; $script:pass++ }
    else { Write-Host "FAIL  $name" -ForegroundColor Red; $script:fail++ }
}

# Runs a request and returns the HTTP status code instead of throwing.
function StatusOf([scriptblock]$call) {
    try { & $call | Out-Null; return 200 }
    catch {
        if ($_.Exception.Response) { return [int]$_.Exception.Response.StatusCode }
        throw
    }
}

$work = Join-Path $env:TEMP ('vault-smoke-' + [guid]::NewGuid())
New-Item -ItemType Directory -Path $work | Out-Null
$src = Join-Path $work 'secret.txt'
Set-Content -Path $src -Value ('hello vault ' + [guid]::NewGuid()) -NoNewline
$srcHash = (Get-FileHash $src -Algorithm SHA256).Hash

try {
    # 1. login and token checks
    $login = Invoke-RestMethod -Method Post -Uri "$Base/api/auth/login" -ContentType 'application/json' `
        -Body (@{ email = $Email; password = $Password } | ConvertTo-Json)
    $auth = @{ Authorization = "Bearer $($login.accessToken)" }
    Check 'login returns an access token' ([bool]$login.accessToken)
    Check 'no token gives 401' ((StatusOf { Invoke-RestMethod -Uri "$Base/api/files" }) -eq 401)
    Check 'admin area refuses a normal user (403)' ((StatusOf { Invoke-RestMethod -Uri "$Base/api/admin/users" -Headers $auth }) -eq 403)

    # 2. upload
    $json = curl.exe -s -X POST -H "Authorization: Bearer $($login.accessToken)" -F "file=@$src" "$Base/api/files"
    $file = $json | ConvertFrom-Json
    Check 'upload returns a file id' ([bool]$file.id)
    Check 'file appears in the list' ((Invoke-RestMethod -Uri "$Base/api/files" -Headers $auth | Where-Object { $_.id -eq $file.id }) -ne $null)

    # 3. stored copy is encrypted
    $storage = Join-Path (Get-Location) 'vault-storage'
    if (Test-Path $storage) {
        $newest = Get-ChildItem $storage -File | Sort-Object LastWriteTime -Descending | Select-Object -First 1
        $raw = [System.Text.Encoding]::GetEncoding('ISO-8859-1').GetString([System.IO.File]::ReadAllBytes($newest.FullName))
        Check 'stored file does not contain the plain text' (-not $raw.Contains('hello vault'))
    } else {
        Write-Host 'SKIP  vault-storage folder not found (run this from the project root)' -ForegroundColor Yellow
    }

    # 4. download and compare
    $down = Join-Path $work 'downloaded.txt'
    Invoke-WebRequest -UseBasicParsing -Uri "$Base/api/files/$($file.id)/download" -Headers $auth -OutFile $down
    Check 'downloaded file is identical to the original' ((Get-FileHash $down -Algorithm SHA256).Hash -eq $srcHash)
    Check 'unknown file id gives 404' ((StatusOf { Invoke-RestMethod -Uri "$Base/api/files/99999999/download" -Headers $auth }) -eq 404)

    # 5. share link with password and a 2 download limit
    $share = Invoke-RestMethod -Method Post -Uri "$Base/api/files/$($file.id)/shares" -Headers $auth `
        -ContentType 'application/json' `
        -Body (@{ expiresInMinutes = 60; maxDownloads = 2; password = 'Pass@1234' } | ConvertTo-Json)
    Check 'share link created' ([bool]$share.token)
    $info = Invoke-RestMethod -Uri "$Base/api/public/shares/$($share.token)"
    Check 'public info says a password is required' ($info.requiresPassword -eq $true)
    Check 'public info shows the file name' ($info.fileName -eq 'secret.txt')

    $pub = "$Base/api/public/shares/$($share.token)/download"
    Check 'download without password is refused (403)' ((StatusOf { Invoke-WebRequest -UseBasicParsing -Method Post -Uri $pub -ContentType 'application/json' -Body '{}' -OutFile (Join-Path $work 'x1') }) -eq 403)
    Check 'download with wrong password is refused (403)' ((StatusOf { Invoke-WebRequest -UseBasicParsing -Method Post -Uri $pub -ContentType 'application/json' -Body '{"password":"nope-nope"}' -OutFile (Join-Path $work 'x2') }) -eq 403)

    $pubFile = Join-Path $work 'public1.txt'
    Invoke-WebRequest -UseBasicParsing -Method Post -Uri $pub -ContentType 'application/json' -Body '{"password":"Pass@1234"}' -OutFile $pubFile
    Check 'public download with the right password works' ((Get-FileHash $pubFile -Algorithm SHA256).Hash -eq $srcHash)
    Check 'second download works' ((StatusOf { Invoke-WebRequest -UseBasicParsing -Method Post -Uri $pub -ContentType 'application/json' -Body '{"password":"Pass@1234"}' -OutFile (Join-Path $work 'public2.txt') }) -eq 200)
    Check 'third download is blocked by the limit (404)' ((StatusOf { Invoke-WebRequest -UseBasicParsing -Method Post -Uri $pub -ContentType 'application/json' -Body '{"password":"Pass@1234"}' -OutFile (Join-Path $work 'public3.txt') }) -eq 404)

    # 6. revoke
    $share2 = Invoke-RestMethod -Method Post -Uri "$Base/api/files/$($file.id)/shares" -Headers $auth `
        -ContentType 'application/json' -Body (@{ expiresInMinutes = 60; maxDownloads = 5 } | ConvertTo-Json)
    Check 'new link works before revoking' ((StatusOf { Invoke-RestMethod -Uri "$Base/api/public/shares/$($share2.token)" }) -eq 200)
    Invoke-RestMethod -Method Delete -Uri "$Base/api/shares/$($share2.shareId)" -Headers $auth | Out-Null
    Check 'revoked link stops working (404)' ((StatusOf { Invoke-RestMethod -Uri "$Base/api/public/shares/$($share2.token)" }) -eq 404)

    # 7. delete
    Invoke-RestMethod -Method Delete -Uri "$Base/api/files/$($file.id)" -Headers $auth | Out-Null
    Check 'deleted file can no longer be downloaded (404)' ((StatusOf { Invoke-RestMethod -Uri "$Base/api/files/$($file.id)/download" -Headers $auth }) -eq 404)
}
finally {
    Remove-Item -Recurse -Force $work -ErrorAction SilentlyContinue
}

Write-Host ''
Write-Host "Passed: $script:pass   Failed: $script:fail"
if ($script:fail -gt 0) { exit 1 }
