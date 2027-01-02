param(
    [switch]$SkipNative
)
$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
$csc = "C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe"
if (-not (Test-Path $csc)) { throw "C# compiler not found at $csc (requires .NET Framework 4.8 on Windows 10/11)." }

$running = Get-Process Sayfill -ErrorAction SilentlyContinue
if ($running) { throw "Sayfill is running. Exit it before rebuilding." }

$nativeDir = Join-Path $root "windows\native"
$dll = Join-Path $nativeDir "target\x86_64-pc-windows-msvc\release\sayfill_core.dll"
if (-not $SkipNative) {
    Push-Location $nativeDir
    try {
        cargo build --release --target x86_64-pc-windows-msvc
        if ($LASTEXITCODE -ne 0) { throw "cargo build failed" }
    } finally { Pop-Location }
}
if (-not (Test-Path $dll)) { throw "Native DLL missing: $dll" }

# Non-suspicious portable layout for local development:
# Sayfill.exe + sayfill_core.dll + models.json side by side in a normal folder.
# No embedded exe/DLL extraction, no custom installer/dropper, no registry writes or shortcuts.
$outDir = Join-Path $root "windows\dist\Sayfill"
if (Test-Path $outDir) { Remove-Item $outDir -Recurse -Force }
New-Item -ItemType Directory -Force -Path $outDir | Out-Null
$src = Get-ChildItem (Join-Path $root "windows\src\*.cs") | ForEach-Object { $_.FullName }
$models = Join-Path $root "android\app\src\main\assets\models.json"
$icon = Join-Path $root "windows\assets\sayfill.ico"
$app = Join-Path $outDir "Sayfill.exe"

$cscArgs = @(
    "/nologo", "/target:winexe", "/platform:x64", "/optimize+", "/langversion:5",
    "/out:$app", "/win32icon:$icon",
    "/r:System.dll", "/r:System.Core.dll", "/r:System.Windows.Forms.dll", "/r:System.Drawing.dll",
    "/r:System.Web.Extensions.dll", "/r:System.IO.Compression.dll"
) + $src
& $csc @cscArgs
if ($LASTEXITCODE -ne 0) { throw "Sayfill.exe build failed" }

Copy-Item $dll (Join-Path $outDir "sayfill_core.dll") -Force
Copy-Item $models (Join-Path $outDir "models.json") -Force

@"
Sayfill Keyboard for Windows (local development build)

Run Sayfill.exe from this folder. Keep sayfill_core.dll and models.json beside it.
No installer, no admin rights, no registry changes, no shortcuts.

Data (settings, notes, language packs) is stored in:
  %LOCALAPPDATA%\Sayfill

Sign the executable and native DLL with an organization-trusted code-signing
certificate before wider distribution. For managed Windows PCs, IT should
allowlist the signed publisher or deploy through a signed MSI/MSIX package.
"@ | Set-Content (Join-Path $outDir "README.txt") -Encoding UTF8

Write-Host "Built portable local folder: $outDir"
Get-ChildItem $outDir | Select-Object Name, Length

