<#
.SYNOPSIS
    Universal Interactive Local Android Build Script (Template for any Android project).
    - Asks: [1] Split APKs or [2] 1 Universal APK
    - Asks: [1] Debug or [2] Release
    - Auto-detects any .jks / .keystore / signing-config.json / Dev-LAB\private\* anywhere in the project,
      or lets you enter an external keystore path outside the project, or build without custom signing.
    - Signs via Android SDK apksigner (works on ANY Android project without modifying build.gradle).
    - Copies output to build\local\<debug|release>\<Project>-<version>-<variant>.apk,
      prints full paths, copies the output folder path to clipboard, and optionally opens Explorer.
#>

$ErrorActionPreference = "Stop"

$ProjectRoot = Resolve-Path (Join-Path $PSScriptRoot "..")
Set-Location $ProjectRoot

# -----------------------------------------------------------------------------
# Helpers
# -----------------------------------------------------------------------------
function Read-PlainPassword {
    param([string]$Prompt, [switch]$AllowEmpty)
    while ($true) {
        $sec = Read-Host -Prompt $Prompt -AsSecureString
        $bstr = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
        try {
            $plain = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)
        } finally {
            [System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
        }
        if ($AllowEmpty -and [string]::IsNullOrEmpty($plain)) { return "" }
        if ($plain.Length -ge 1) { return $plain }
        Write-Host "  Password cannot be empty." -ForegroundColor Yellow
    }
}

function Get-ProjectMetadata {
    $projName = Split-Path -Leaf $ProjectRoot
    $settingsFiles = @("settings.gradle.kts", "settings.gradle") | ForEach-Object { Join-Path $ProjectRoot $_ } | Where-Object { Test-Path $_ }
    foreach ($sf in $settingsFiles) {
        $m = Select-String -Path $sf -Pattern 'rootProject\.name\s*=\s*["'']([^"'']+)["'']'
        if ($m) { $projName = $m.Matches[0].Groups[1].Value; break }
    }

    $version = "1.0.0"
    $flavors = New-Object System.Collections.Generic.List[string]
    $gradleFiles = @("app\build.gradle.kts", "app\build.gradle") | ForEach-Object { Join-Path $ProjectRoot $_ } | Where-Object { Test-Path $_ }
    foreach ($gf in $gradleFiles) {
        $raw = Get-Content -Path $gf -Raw
        $m = [regex]::Match($raw, 'versionName\s*=?\s*["'']([^"'']+)["'']')
        if ($m.Success) { $version = $m.Groups[1].Value }

        # Parse productFlavors { ... } if present
        $pfMatch = [regex]::Match($raw, 'productFlavors\s*\{')
        if ($pfMatch.Success) {
            $start = $pfMatch.Index + $pfMatch.Length
            $depth = 1
            $i = $start
            while ($i -lt $raw.Length -and $depth -gt 0) {
                if ($raw[$i] -eq '{') { $depth++ }
                elseif ($raw[$i] -eq '}') { $depth-- }
                $i++
            }
            $pfBlock = $raw.Substring($start, [Math]::Max(0, $i - $start - 1))
            # Match top-level flavor blocks inside productFlavors (create("name") or name {)
            $flavorMatches = [regex]::Matches($pfBlock, '(?m)^\s*(?:create\(["'']([a-zA-Z0-9_]+)["'']\)|([a-zA-Z0-9_]+))\s*\{')
            foreach ($fm in $flavorMatches) {
                $fname = if ($fm.Groups[1].Success) { $fm.Groups[1].Value } else { $fm.Groups[2].Value }
                if ($fname -and -not $flavors.Contains($fname)) {
                    $flavors.Add($fname)
                }
            }
        }
        break
    }

    return @{ Name = ($projName -replace '\s+', '-'); Version = $version; Flavors = $flavors }
}

function Ensure-GitIgnored {
    param([string]$Entry)
    $giPath = Join-Path $ProjectRoot ".gitignore"
    if (Test-Path $giPath) {
        $content = Get-Content -Path $giPath -Raw
        $escaped = [regex]::Escape($Entry)
        if ($content -notmatch "(?m)^$escaped\s*$") {
            Add-Content -Path $giPath -Value "`n$Entry"
            Write-Host "[OK] Added '$Entry' to .gitignore" -ForegroundColor Green
        }
    }
}

function Find-ApkSigner {
    $SdkDir = $env:ANDROID_HOME
    if (-not $SdkDir) { $SdkDir = $env:ANDROID_SDK_ROOT }
    $LocalProps = Join-Path $ProjectRoot "local.properties"
    if (-not $SdkDir -and (Test-Path $LocalProps)) {
        $Match = Select-String -Path $LocalProps -Pattern '^sdk\.dir=(.+)$'
        if ($Match) {
            $SdkDir = $Match.Matches[0].Groups[1].Value -replace '\\\\', '\' -replace '\\:', ':'
        }
    }
    if (-not $SdkDir) {
        $DefaultSdk = Join-Path $env:LOCALAPPDATA "Android\Sdk"
        if (Test-Path $DefaultSdk) { $SdkDir = $DefaultSdk }
    }
    if (-not $SdkDir -or -not (Test-Path $SdkDir)) { return $null }

    $BuildToolsRoot = Join-Path $SdkDir "build-tools"
    if (-not (Test-Path $BuildToolsRoot)) { return $null }

    return Get-ChildItem -Path $BuildToolsRoot -Directory |
        Sort-Object Name -Descending |
        ForEach-Object { Join-Path $_.FullName "apksigner.bat" } |
        Where-Object { Test-Path $_ } |
        Select-Object -First 1
}

function Find-ProjectKeystores {
    $candidates = New-Object System.Collections.Generic.List[string]

    # 1. Recursive search for .jks / .keystore anywhere in project (skipping .git, .gradle, build)
    Get-ChildItem -Path $ProjectRoot -Recurse -File -ErrorAction SilentlyContinue |
        Where-Object {
            $_.FullName -notmatch '\\(\.git|\.gradle|build)\\' -and
            ($_.Extension -in @(".jks", ".keystore") -or $_.DirectoryName -match '\\Dev-LAB\\private$')
        } |
        ForEach-Object {
            if (-not $candidates.Contains($_.FullName)) {
                $candidates.Add($_.FullName)
            }
        }

    return $candidates
}

function Get-KeystoreFromConfig {
    $cfgPath = Join-Path $ProjectRoot "signing-config.json"
    if (Test-Path $cfgPath) {
        try {
            $cfg = Get-Content -Path $cfgPath -Raw | ConvertFrom-Json
            if ($cfg.keystorePath -and $cfg.keystorePassword -and $cfg.keystorePassword -ne "CHANGE_ME") {
                $full = if ([System.IO.Path]::IsPathRooted($cfg.keystorePath)) { $cfg.keystorePath } else { Join-Path $ProjectRoot $cfg.keystorePath }
                if (Test-Path $full) {
                    return @{
                        ConfigFile       = $cfgPath
                        KeystorePath     = (Resolve-Path $full).Path
                        KeystorePassword = [string]$cfg.keystorePassword
                        KeyAlias         = [string]$cfg.keyAlias
                        KeyPassword      = [string]$cfg.keyPassword
                    }
                }
            }
        } catch { }
    }
    return $null
}

# -----------------------------------------------------------------------------
# 1. Prompts: Split vs Universal, Debug vs Release
# -----------------------------------------------------------------------------
$meta = Get-ProjectMetadata

Write-Host ""
Write-Host "========================================================" -ForegroundColor Cyan
Write-Host "   Local Android Builder - $($meta.Name) v$($meta.Version)" -ForegroundColor Yellow
Write-Host "========================================================" -ForegroundColor Cyan
Write-Host ""

Write-Host "Select APK output:" -ForegroundColor White
Write-Host "  [1] Build Split APKs (all ABIs)"
Write-Host "  [2] Build 1 Universal APK"
$splitChoice = Read-Host "Choice (1 or 2, default 2)"
$wantSplits = ($splitChoice -eq "1")

Write-Host ""
Write-Host "Select build type:" -ForegroundColor White
Write-Host "  [1] Debug"
Write-Host "  [2] Release"
$typeChoice = Read-Host "Choice (1 or 2, default 1)"
$isRelease = ($typeChoice -eq "2")
$buildTypeName = if ($isRelease) { "release" } else { "debug" }
$buildTypeCap = if ($isRelease) { "Release" } else { "Debug" }

$selectedFlavor = ""
if ($meta.Flavors.Count -gt 0) {
    Write-Host ""
    Write-Host "Product flavors detected:" -ForegroundColor White
    for ($fi = 0; $fi -lt $meta.Flavors.Count; $fi++) {
        Write-Host "  [$($fi + 1)] $($meta.Flavors[$fi])"
    }
    Write-Host "  [A] All flavors"
    $flChoice = Read-Host "Select flavor (default 1)"
    if (-not $flChoice) { $flChoice = "1" }
    if ($flChoice -notmatch "^[aA]$" -and ($flChoice -as [int]) -ge 1 -and ($flChoice -as [int]) -le $meta.Flavors.Count) {
        $selectedFlavor = $meta.Flavors[[int]$flChoice - 1]
    }
}

$gradleTask = if ($selectedFlavor) {
    $flCap = $selectedFlavor.Substring(0, 1).ToUpper() + $selectedFlavor.Substring(1)
    "assemble$flCap$buildTypeCap"
} else {
    "assemble$buildTypeCap"
}

# -----------------------------------------------------------------------------
# 2. Signing Detection & Selection
# -----------------------------------------------------------------------------
$signingInfo = $null
$savedCfg = Get-KeystoreFromConfig
$detectedKeys = Find-ProjectKeystores

Write-Host ""
Write-Host "Signing configuration ($buildTypeName):" -ForegroundColor White

$menuIndex = 1
$menuActions = @{}

if ($savedCfg) {
    Write-Host "  [$menuIndex] Use signing-config.json ($($savedCfg.KeyAlias) -> $($savedCfg.KeystorePath))" -ForegroundColor Green
    $menuActions["$menuIndex"] = @{ Type = "SavedConfig"; Data = $savedCfg }
    $menuIndex++
}

foreach ($ks in $detectedKeys) {
    $rel = $ks.Replace("$ProjectRoot\", "")
    Write-Host "  [$menuIndex] Use detected keystore: $rel"
    $menuActions["$menuIndex"] = @{ Type = "KeystoreFile"; Path = $ks }
    $menuIndex++
}

Write-Host "  [$menuIndex] Enter custom keystore path (outside project or nested)"
$customIdx = "$menuIndex"
$menuActions[$customIdx] = @{ Type = "CustomPath" }
$menuIndex++

Write-Host "  [$menuIndex] No custom key (use default Gradle debug/unsigned build)"
$noneIdx = "$menuIndex"
$menuActions[$noneIdx] = @{ Type = "None" }

$defaultSignIdx = if ($isRelease -and $savedCfg) { "1" } elseif ($isRelease -and $detectedKeys.Count -gt 0) { "1" } else { $noneIdx }
$signChoice = Read-Host "Choice (default $defaultSignIdx)"
if (-not $signChoice) { $signChoice = $defaultSignIdx }

$selectedAction = $menuActions[$signChoice]
if (-not $selectedAction) { $selectedAction = $menuActions[$noneIdx] }

if ($selectedAction.Type -eq "SavedConfig") {
    $signingInfo = $selectedAction.Data
} elseif ($selectedAction.Type -eq "KeystoreFile" -or $selectedAction.Type -eq "CustomPath") {
    $ksPath = if ($selectedAction.Type -eq "KeystoreFile") {
        $selectedAction.Path
    } else {
        (Read-Host "Enter full or relative path to keystore").Trim('"', "'")
    }

    if ($ksPath -and -not [System.IO.Path]::IsPathRooted($ksPath)) {
        $ksPath = Join-Path $ProjectRoot $ksPath
    }

    if (-not $ksPath -or -not (Test-Path $ksPath)) {
        Write-Warning "Keystore not found at '$ksPath'. Proceeding without custom signing."
    } else {
        $ksPass = Read-PlainPassword -Prompt "Keystore password"
        $alias = Read-Host "Key alias (default: gleam)"
        if (-not $alias) { $alias = "gleam" }
        $kPass = Read-PlainPassword -Prompt "Key password (press Enter to use keystore password)" -AllowEmpty
        if (-not $kPass) { $kPass = $ksPass }

        $signingInfo = @{
            KeystorePath     = (Resolve-Path $ksPath).Path
            KeystorePassword = $ksPass
            KeyAlias         = $alias
            KeyPassword      = $kPass
        }

        $saveChoice = Read-Host "Save to gitignored signing-config.json for future builds? (y/N)"
        if ($saveChoice -match "^[yY]") {
            Ensure-GitIgnored -Entry "signing-config.json"
            $rootPrefix = "$ProjectRoot\"
            $savedPath = if ($signingInfo.KeystorePath.StartsWith($rootPrefix, [System.StringComparison]::OrdinalIgnoreCase)) {
                $signingInfo.KeystorePath.Substring($rootPrefix.Length)
            } else {
                $signingInfo.KeystorePath
            }
            @{
                keystorePath     = $savedPath
                keystorePassword = $ksPass
                keyAlias         = $alias
                keyPassword      = $kPass
            } | ConvertTo-Json -Depth 2 | Set-Content -Path (Join-Path $ProjectRoot "signing-config.json") -Encoding UTF8
            Write-Host "[OK] Saved signing-config.json (path: $savedPath)" -ForegroundColor Green
        }
    }
}

# -----------------------------------------------------------------------------
# 3. Run Gradle Build
# -----------------------------------------------------------------------------
Write-Host ""
Write-Host "[*] Running .\\gradlew.bat $gradleTask ..." -ForegroundColor Cyan

$gradlew = Join-Path $ProjectRoot "gradlew.bat"
if (-not (Test-Path $gradlew)) {
    Write-Error "gradlew.bat not found in '$ProjectRoot'. Run this script from an Android project's scripts/ folder."
    exit 1
}

& $gradlew $gradleTask
if ($LASTEXITCODE -ne 0) {
    Write-Error "Gradle build failed with exit code $LASTEXITCODE"
    exit $LASTEXITCODE
}

# -----------------------------------------------------------------------------
# 4. Collect, Package & Optionally Sign APKs
# -----------------------------------------------------------------------------
$gradleApkRoot = Join-Path $ProjectRoot "app\build\outputs\apk"
$gradleApkDir = Join-Path $gradleApkRoot $buildTypeName
$allApks = @()

if ($selectedFlavor -and (Test-Path (Join-Path $gradleApkRoot "$selectedFlavor\$buildTypeName"))) {
    $allApks = Get-ChildItem -Path (Join-Path $gradleApkRoot "$selectedFlavor\$buildTypeName") -Filter "*.apk"
} elseif (Test-Path $gradleApkDir) {
    $allApks = Get-ChildItem -Path $gradleApkDir -Filter "*.apk"
} else {
    # Fallback for multi-flavor / custom output layouts
    $allApks = Get-ChildItem -Path $gradleApkRoot -Recurse -Filter "*.apk" -ErrorAction SilentlyContinue |
        Where-Object { $_.DirectoryName -match "\\$buildTypeName$" -and (-not $selectedFlavor -or $_.DirectoryName -match "\\$selectedFlavor\\") }
}

if ($allApks.Count -eq 0) {
    Write-Error "No APKs generated under '$gradleApkRoot' for $gradleTask."
    exit 1
}

$selectedApks = @()
if ($wantSplits) {
    $splitOnly = $allApks | Where-Object { $_.Name -notmatch "universal" }
    if ($splitOnly.Count -gt 0) {
        $selectedApks = $allApks
    } else {
        Write-Warning "ABI splits are not enabled in this project's build.gradle. Exporting the generated APK."
        $selectedApks = $allApks
    }
} else {
    $universal = $allApks | Where-Object { $_.Name -match "universal" } | Select-Object -First 1
    if ($universal) {
        $selectedApks = @($universal)
    } else {
        $selectedApks = @($allApks | Select-Object -First 1)
    }
}

$outDir = Join-Path $ProjectRoot "build\local\$buildTypeName"
if (-not (Test-Path $outDir)) {
    New-Item -ItemType Directory -Path $outDir -Force | Out-Null
}

$apksigner = $null
if ($signingInfo) {
    $apksigner = Find-ApkSigner
    if (-not $apksigner) {
        Write-Warning "apksigner.bat not found in Android SDK build-tools. APKs will keep Gradle's default signature."
    }
}

Write-Host ""
Write-Host "[*] Packaging APK(s)..." -ForegroundColor Cyan

$results = @()
foreach ($apk in $selectedApks) {
    $variantTag = $apk.BaseName -replace '^app-', ''
    $destName = "$($meta.Name)-$($meta.Version)-$variantTag.apk"
    $destPath = Join-Path $outDir $destName
    Copy-Item -Path $apk.FullName -Destination $destPath -Force

    $sigStatus = if ($isRelease) { "Gradle Default" } else { "Debug Key" }

    if ($signingInfo -and $apksigner) {
        & $apksigner sign `
            --ks $signingInfo.KeystorePath `
            --ks-pass "pass:$($signingInfo.KeystorePassword)" `
            --ks-key-alias $signingInfo.KeyAlias `
            --key-pass "pass:$($signingInfo.KeyPassword)" `
            $destPath
        if ($LASTEXITCODE -ne 0) {
            Write-Error "apksigner failed for $destPath"
            exit $LASTEXITCODE
        }
        & $apksigner verify --print-certs $destPath | Out-Null
        if ($LASTEXITCODE -ne 0) {
            Write-Error "Signature verification failed for $destPath"
            exit $LASTEXITCODE
        }
        $sigStatus = "Signed ($($signingInfo.KeyAlias))"
    }

    $sizeMb = [math]::Round((Get-Item $destPath).Length / 1MB, 2)
    $results += [PSCustomObject]@{
        File      = $destName
        "Size(MB)"= "$sizeMb MB"
        Signature = $sigStatus
        Path      = $destPath
    }
}

Write-Host ""
Write-Host "========================================================" -ForegroundColor Green
Write-Host "   Build Complete!" -ForegroundColor Green
Write-Host "========================================================" -ForegroundColor Green
$results | Format-Table -AutoSize

Write-Host "Output Folder (copied to clipboard):" -ForegroundColor Cyan
Write-Host "  $outDir" -ForegroundColor White
Set-Clipboard -Value $outDir

Write-Host ""
$openExp = Read-Host "Open output folder in File Explorer? (y/N)"
if ($openExp -match "^[yY]") {
    Start-Process explorer.exe $outDir
}
