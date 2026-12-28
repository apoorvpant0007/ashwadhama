$ErrorActionPreference = 'Stop'
$dest = Join-Path $PSScriptRoot '.env'
if (Test-Path -LiteralPath $dest) { throw 'Existing .env left untouched.' }
function New-SecretValue {
    $bytes = New-Object byte[] 32
    $generator = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $generator.GetBytes($bytes) } finally { $generator.Dispose() }
    [Convert]::ToBase64String($bytes)
}
$content = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot '.env.example')
$content = $content.Replace('DB_PASSWORD=', 'DB_PASSWORD=' + (New-SecretValue))
$content = $content.Replace('JWT_SECRET=', 'JWT_SECRET=' + (New-SecretValue))
[IO.File]::WriteAllText($dest, $content, [Text.UTF8Encoding]::new($false))
Write-Output 'Created .env. Keep it private.'
