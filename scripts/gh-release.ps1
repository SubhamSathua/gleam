<#
.SYNOPSIS
    Interactive GitHub Release tagger (gh-release).
    - Auto-detects app name, versionName, and productFlavors from Gradle files
    - Lets you select a flavor (if project has multiple) and mark as Pre-release
    - Verifies .github/release/<version>.md exists (creates template if missing)
    - Creates an annotated Git tag with your message and optionally pushes to origin
#>

$ErrorActionPreference = "Stop"

$ProjectRoot = Resolve-Path (Join-Path $PSScriptRoot "..")
Set-Location $ProjectRoot

# Detect app name, versionName & productFlavors
$AppName = Split-Path -Leaf $ProjectRoot
foreach ($sf in @("settings.gradle.kts", "settings.gradle")) {
    $p = Join-Path $ProjectRoot $sf
    if (Test-Path $p) {
        $m = Select-String -Path $p -Pattern 'rootProject\.name\s*=\s*["'']([^"'']+)["'']'
        if ($m) { $AppName = $m.Matches[0].Groups[1].Value; break }
    }
}

$DefaultVer = "1.0.0"
$Flavors = New-Object System.Collections.Generic.List[string]
foreach ($gf in @("app\build.gradle.kts", "app\build.gradle")) {
    $p = Join-Path $ProjectRoot $gf
    if (Test-Path $p) {
        $raw = Get-Content -Path $p -Raw
        $m = [regex]::Match($raw, 'versionName\s*=?\s*["'']([^"'']+)["'']')
        if ($m.Success) { $DefaultVer = $m.Groups[1].Value }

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
            $flavorMatches = [regex]::Matches($pfBlock, '(?m)^\s*(?:create\(["'']([a-zA-Z0-9_]+)["'']\)|([a-zA-Z0-9_]+))\s*\{')
            foreach ($fm in $flavorMatches) {
                $fname = if ($fm.Groups[1].Success) { $fm.Groups[1].Value } else { $fm.Groups[2].Value }
                if ($fname -and -not $Flavors.Contains($fname)) {
                    $Flavors.Add($fname)
                }
            }
        }
        break
    }
}

Write-Host ""
Write-Host "========================================================" -ForegroundColor Cyan
Write-Host "   $AppName GitHub Release Tagger (gh-release)" -ForegroundColor Yellow
Write-Host "========================================================" -ForegroundColor Cyan
Write-Host ""

# 1. Optional Flavor selection (if productFlavors exist)
$SelectedFlavor = ""
if ($Flavors.Count -gt 0) {
    Write-Host "Product flavors detected:" -ForegroundColor White
    for ($fi = 0; $fi -lt $Flavors.Count; $fi++) {
        Write-Host "  [$($fi + 1)] $($Flavors[$fi])"
    }
    Write-Host "  [0] Default / All"
    $flChoice = Read-Host "Select flavor (default 0)"
    if ($flChoice -and ($flChoice -as [int]) -ge 1 -and ($flChoice -as [int]) -le $Flavors.Count) {
        $SelectedFlavor = $Flavors[[int]$flChoice - 1]
    }
    Write-Host ""
}

# 2. Tag / Version input
$SuggestedTag = if ($SelectedFlavor) { "v$DefaultVer-$SelectedFlavor" } else { "v$DefaultVer" }
$RawTag = Read-Host "Enter release tag/version (default: $SuggestedTag)"
if (-not $RawTag) { $RawTag = $SuggestedTag }

$CleanVer = $RawTag.TrimStart('v', 'V')

# 3. Pre-release toggle
$AutoPre = ($CleanVer -match "(?i)(alpha|beta|rc|dev|preview|staging)") -or ($SelectedFlavor -match "(?i)(alpha|beta|rc|dev|preview|staging)")
$PreDefaultText = if ($AutoPre) { "Y/n" } else { "y/N" }
$PreChoice = Read-Host "Mark as Pre-release? ($PreDefaultText)"
$IsPrerelease = if ($AutoPre) { $PreChoice -notmatch "^[nN]" } else { $PreChoice -match "^[yY]" }

if ($IsPrerelease -and ($CleanVer -notmatch "(?i)(alpha|beta|rc|dev|preview|staging)")) {
    $Suffix = Read-Host "Enter pre-release tag suffix (default: -beta.1)"
    if (-not $Suffix) { $Suffix = "-beta.1" }
    if (-not $Suffix.StartsWith("-")) { $Suffix = "-$Suffix" }
    $CleanVer = "$CleanVer$Suffix"
}

$TagName = "v$CleanVer"

Write-Host ""
Write-Host "  Tag          : $TagName" -ForegroundColor White
if ($SelectedFlavor) {
    Write-Host "  Flavor       : $SelectedFlavor" -ForegroundColor White
}
Write-Host "  Note File    : .github/release/$CleanVer.md" -ForegroundColor White
Write-Host "  Release Type : $(if ($IsPrerelease) { 'Pre-release' } else { 'Stable Release' })" -ForegroundColor $(if ($IsPrerelease) { 'Yellow' } else { 'Green' })
Write-Host ""

# 4. Check .github/release/<version>.md
$ReleaseDir = Join-Path $ProjectRoot ".github\release"
if (-not (Test-Path $ReleaseDir)) {
    New-Item -ItemType Directory -Path $ReleaseDir -Force | Out-Null
}
$NotePath = Join-Path $ReleaseDir "$CleanVer.md"

if (-not (Test-Path $NotePath)) {
    Write-Host "[!] Release note not found at .github/release/$CleanVer.md" -ForegroundColor Yellow
    $createNote = Read-Host "Create a starter release note file now? (Y/n)"
    if ($createNote -notmatch "^[nN]") {
        $starter = @(
            "Another update is out 🙂",
            "",
            "### What's Changed",
            "- ",
            ""
        ) -join "`n"
        Set-Content -Path $NotePath -Value $starter -Encoding UTF8
        Write-Host "[OK] Created $NotePath - edit it before pushing if you want custom notes." -ForegroundColor Green
    }
} else {
    Write-Host "[OK] Found release note: .github/release/$CleanVer.md" -ForegroundColor Green
}

Write-Host ""
$TagMsg = Read-Host "Enter tag message (default: '$AppName $TagName')"
if (-not $TagMsg) { $TagMsg = "$AppName $TagName" }

# 5. Create Tag
$existing = git tag -l $TagName
if ($existing) {
    $replace = Read-Host "Tag '$TagName' already exists locally. Replace it? (y/N)"
    if ($replace -match "^[yY]") {
        git tag -d $TagName | Out-Null
    } else {
        Write-Host "Cancelled." -ForegroundColor Yellow
        exit 0
    }
}

git tag -a $TagName -m $TagMsg
if ($LASTEXITCODE -ne 0) {
    Write-Error "Failed to create tag '$TagName'."
    exit $LASTEXITCODE
}
Write-Host "[OK] Created tag '$TagName'" -ForegroundColor Green

# 6. Push Tag
Write-Host ""
$pushChoice = Read-Host "Push tag '$TagName' to origin now? (y/N)"
if ($pushChoice -match "^[yY]") {
    git push origin $TagName
    if ($LASTEXITCODE -ne 0) {
        Write-Error "Failed to push tag '$TagName' to origin."
        exit $LASTEXITCODE
    }
    Write-Host "[OK] Pushed '$TagName' to origin! GitHub Actions release pipeline will start shortly." -ForegroundColor Green
} else {
    Write-Host "Tag created locally. Run 'git push origin $TagName' whenever you are ready." -ForegroundColor Cyan
}
