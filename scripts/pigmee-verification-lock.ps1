param([Parameter(Mandatory = $true)][string]$Repo)
$directory = Join-Path $Repo 'build'
New-Item -ItemType Directory -Path $directory -Force | Out-Null
try {
    [System.IO.File]::Open((Join-Path $directory 'pigmee-verification.lock'), [System.IO.FileMode]::OpenOrCreate,
        [System.IO.FileAccess]::ReadWrite, [System.IO.FileShare]::None)
} catch [System.IO.IOException] {
    throw 'A Pigmee verification already owns the development class directory. Complete that run before starting another verifier.'
}
