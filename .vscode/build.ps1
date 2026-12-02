
$ErrorActionPreference = "Stop"

# Xác định thư mục gốc của project
$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $projectRoot

$srcRoot = Join-Path $projectRoot "src"
$outRoot = Join-Path $projectRoot "out"

# Tạo thư mục out nếu chưa tồn tại
if (!(Test-Path $outRoot)) {
    New-Item -ItemType Directory -Path $outRoot | Out-Null
}

# Tìm các file Java cần biên dịch
$changed = @(
    Get-ChildItem $srcRoot -Recurse -Filter *.java | Where-Object {
        $relative = $_.FullName.Substring($srcRoot.Length + 1)
        $classRelative = [IO.Path]::ChangeExtension($relative, ".class")
        $classPath = Join-Path $outRoot $classRelative

        (!(Test-Path $classPath)) -or
        ($_.LastWriteTimeUtc -gt (Get-Item $classPath).LastWriteTimeUtc)
    }
)

# Biên dịch những file cần thiết
if ($changed.Count -gt 0) {
    Write-Host "Compiling $($changed.Count) Java file(s)..."

    $files = @($changed | ForEach-Object { $_.FullName })

    & javac --release 25 -encoding UTF-8 -d $outRoot -classpath $outRoot -sourcepath $srcRoot $files

    if ($LASTEXITCODE -ne 0) {
        exit 1
    }
}
else {
    Write-Host "Java files are up to date."
}

# Chỉ copy asset mới hoặc đã thay đổi
$assetsRoot = Join-Path $projectRoot "assets"
$destAssets = Join-Path $outRoot "assets"

if (Test-Path $assetsRoot) {
    $assetFiles = Get-ChildItem $assetsRoot -Recurse -File

    foreach ($file in $assetFiles) {
        $relative = $file.FullName.Substring($assetsRoot.Length + 1)
        $destination = Join-Path $destAssets $relative

        $shouldCopy = $true

        if (Test-Path $destination) {
            $oldFile = Get-Item $destination

            $shouldCopy = (
                $file.Length -ne $oldFile.Length -or
                $file.LastWriteTimeUtc -gt $oldFile.LastWriteTimeUtc
            )
        }

        if ($shouldCopy) {
            $folder = Split-Path -Parent $destination

            if (!(Test-Path $folder)) {
                New-Item -ItemType Directory -Path $folder -Force | Out-Null
            }

            Copy-Item $file.FullName $destination -Force
        }
    }
}

Write-Host "Build completed."
