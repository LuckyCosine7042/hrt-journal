[CmdletBinding()]
param([switch]$Offline)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$sourceRepo = 'LuckyCosine7042/hrt-journal'
$feedRepo = 'LuckyCosine7042/hrt-journal-updates'
$signerFingerprint = '725d5ba11f611cd7274008ae97060a9e5ac1b52de3b95814837e36dbbe7dae52'

function Invoke-Checked {
    param([string]$Program, [string[]]$Arguments)
    $result = & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Program failed with exit code $LASTEXITCODE." }
    return $result
}

Push-Location (Split-Path -Parent $PSScriptRoot)
try {
    $sourceInfo = Invoke-Checked gh @('repo', 'view', $sourceRepo, '--json', 'visibility,defaultBranchRef') | ConvertFrom-Json
    $feedInfo = Invoke-Checked gh @('repo', 'view', $feedRepo, '--json', 'visibility,defaultBranchRef') | ConvertFrom-Json
    if ($sourceInfo.visibility -ne 'PUBLIC' -or $feedInfo.visibility -ne 'PUBLIC') {
        throw 'Expected public source and update metadata repositories.'
    }
    if ($sourceInfo.defaultBranchRef.name -ne 'main' -or $feedInfo.defaultBranchRef.name -ne 'main') {
        throw 'Expected both repositories to use main as the default branch.'
    }
    if (Invoke-Checked git @('status', '--porcelain', '--untracked-files=normal')) {
        throw 'Commit and push the source changes on main before publishing an update.'
    }
    $commit = Invoke-Checked git @('rev-parse', 'HEAD')
    $remoteCommit = Invoke-Checked gh @('api', "repos/$sourceRepo/git/ref/heads/main", '--jq', '.object.sha')
    if ($commit -ne $remoteCommit) { throw 'The checked-out commit must match the published main branch.' }

    $sdkRoot = $env:ANDROID_HOME
    if (-not $sdkRoot) { $sdkRoot = $env:ANDROID_SDK_ROOT }
    if (-not $sdkRoot -and $env:LOCALAPPDATA) { $sdkRoot = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
    if (-not $sdkRoot -or -not (Test-Path -LiteralPath $sdkRoot)) { throw 'Set ANDROID_HOME to the Android SDK.' }
    $buildTools = Get-ChildItem (Join-Path $sdkRoot 'build-tools') -Directory |
        Where-Object {
            $_.Name -match '^\d+\.\d+\.\d+$' -and
            (Test-Path -LiteralPath (Join-Path $_.FullName 'aapt2.exe')) -and
            (Test-Path -LiteralPath (Join-Path $_.FullName 'apksigner.bat'))
        } | Sort-Object { [version]$_.Name } -Descending | Select-Object -First 1
    if (-not $buildTools) { throw 'Install Android SDK Build Tools to verify the APK.' }

    $gradleArgs = @(':app:assembleDebug', '--console=plain')
    if ($Offline) { $gradleArgs += '--offline' }
    Invoke-Checked '.\gradlew.bat' $gradleArgs | Out-Host

    $apk = (Get-Item -LiteralPath 'app/build/outputs/apk/debug/app-debug.apk').FullName
    $package = Invoke-Checked (Join-Path $buildTools.FullName 'aapt2.exe') @('dump', 'badging', $apk) |
        Select-String '^package:' | Select-Object -First 1
    if ($package.Line -notmatch "^package: name='org\.localjournal\.mobile' versionCode='([0-9]+)' versionName='([0-9]+\.[0-9]+\.[0-9]+)'") {
        throw 'Unexpected package ID or invalid version.'
    }
    $code = [int]$Matches[1]
    $name = $Matches[2]
    $cert = Invoke-Checked (Join-Path $buildTools.FullName 'apksigner.bat') @('verify', '--min-sdk-version', '26', '--print-certs', $apk) |
        Select-String 'certificate SHA-256 digest:' | Select-Object -First 1
    if ($cert.Line.Trim() -notlike "*: $signerFingerprint") {
        throw 'The APK signer differs from the installed builds. Use the existing signing key.'
    }
    $hash = (Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash.ToLowerInvariant()
    $tag = "v$name-$code"
    $releaseUrl = "https://github.com/$sourceRepo/releases/tag/$tag"

    $paths = @(Invoke-Checked gh @('api', "repos/$feedRepo/contents", '--jq', '.[].name'))
    if ($paths | Where-Object { $_ -notin @('README.md', 'update.json') }) {
        throw 'Unexpected files in the public metadata repository.'
    }
    $existing = $null
    if ('update.json' -in $paths) {
        $existing = Invoke-Checked gh @('api', "repos/$feedRepo/contents/update.json") | ConvertFrom-Json
        $current = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($existing.content)) | ConvertFrom-Json
        if ([int]$current.versionCode -gt $code) { throw 'This APK is older than the published version.' }
        if ([int]$current.versionCode -eq $code -and $current.sha256 -ne $hash) {
            throw 'This version is already published with a different APK. Increase versionCode.'
        }
    }

    $releaseTags = @(Invoke-Checked gh @('api', '--paginate', "repos/$sourceRepo/releases", '--jq', '.[].tag_name'))
    if ($tag -notin $releaseTags) {
        $notes = [IO.Path]::GetTempFileName()
        try {
            $log = Get-Content -LiteralPath 'CHANGELOG.md' -Raw -Encoding UTF8
            $heading = [regex]::Escape("## $name · $code")
            $section = [regex]::Match($log, "(?ms)^$heading\s*\r?\n(.*?)(?=^## |\z)")
            $body = @($section.Groups[1].Value.Trim(), '', "SHA-256: $hash", '', "Source commit: $commit") -join [Environment]::NewLine
            [IO.File]::WriteAllText($notes, $body, [Text.UTF8Encoding]::new($false))
            Invoke-Checked gh @('release', 'create', $tag, $apk, '--repo', $sourceRepo,
                '--target', $commit, '--title', "hrt＆Journal $name ($code)", '--notes-file', $notes, '--latest') | Out-Host
        } finally {
            Remove-Item -LiteralPath $notes
        }
    }
    $release = Invoke-Checked gh @('api', "repos/$sourceRepo/releases/tags/$tag") | ConvertFrom-Json
    $asset = @($release.assets | Where-Object { $_.name -eq 'app-debug.apk' -and $_.state -eq 'uploaded' })
    if ($release.draft -or $asset.Count -ne 1 -or $asset[0].digest -ne "sha256:$hash" -or $release.html_url -ne $releaseUrl) {
        throw 'Published APK failed verification. The update manifest was not changed.'
    }

    $apkUrl = $asset[0].browser_download_url
    if ($apkUrl -ne "https://github.com/$sourceRepo/releases/download/$tag/app-debug.apk") { throw 'Unexpected download URL.' }
    if ($existing -and [int]$current.versionCode -eq $code -and $current.versionName -eq $name -and $current.url -eq $apkUrl -and $current.PSObject.Properties["apkUrl"] -and $current.apkUrl -eq $apkUrl) {
        Write-Output $releaseUrl
        return
    }
    $metadata = [ordered]@{ versionName = $name; versionCode = $code; url = $apkUrl; apkUrl = $apkUrl; releasePage = $releaseUrl; sha256 = $hash }
    $content = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes(($metadata | ConvertTo-Json) + [Environment]::NewLine))
    $apiArgs = @('api', '--method', 'PUT', "repos/$feedRepo/contents/update.json",
        '-f', "message=Publish update $tag", '-f', "content=$content", '-f', 'branch=main')
    if ($existing) { $apiArgs += @('-f', "sha=$($existing.sha)") }
    Invoke-Checked gh $apiArgs | Out-Null
    Write-Output $releaseUrl
} finally {
    Pop-Location
}
