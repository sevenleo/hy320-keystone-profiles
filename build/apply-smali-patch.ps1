# Keystone Profiles — smali transform script
# Applies to a decoded apktool tree root (folder containing AndroidManifest.xml + smali\).
# Idempotent: running twice FAILS LOUDLY (throws) so it never silently double-patches.
param([Parameter(Mandatory=$true)][string]$Tree)

$ErrorActionPreference = 'Stop'
$root = Resolve-Path $Tree
if (-not (Test-Path (Join-Path $root 'AndroidManifest.xml'))) {
    throw "Not an apktool tree root: $root"
}

$smaliFiles = Get-ChildItem -Path (Join-Path $root 'smali') -Recurse -Filter '*.smali' -File
if ($smaliFiles.Count -eq 0) { throw "No smali files found under $root\smali" }

function Replace-Literal([string]$path, [string]$old, [string]$new, [ref]$count) {
    $content = [System.IO.File]::ReadAllText($path)
    $c = 0
    $sb = new-object System.Text.StringBuilder
    $idx = 0
    while ($true) {
        $p = $content.IndexOf($old, $idx)
        if ($p -lt 0) {
            $sb.Append($content.Substring($idx)) | Out-Null
            break
        }
        $c++
        $sb.Append($content.Substring($idx, $p - $idx)) | Out-Null
        $sb.Append($new) | Out-Null
        $idx = $p + $old.Length
    }
    $count.Value += $c
    if ($c -gt 0) { [System.IO.File]::WriteAllText($path, $sb.ToString()) }
    return $c
}

function Count-Literal([string]$pattern, [string[]]$paths) {
    $n = 0
    foreach ($p in $paths) {
        $content = [System.IO.File]::ReadAllText($p)
        $idx = 0
        while ($true) {
            $p2 = $content.IndexOf($pattern, $idx)
            if ($p2 -lt 0) { break }
            $n++
            $idx = $p2 + $pattern.Length
        }
    }
    return $n
}

# ---------- Transform 1: route property writes (expect 71) ----------
$oldSet = 'Landroid/os/SystemProperties;->set(Ljava/lang/String;Ljava/lang/String;)V'
$newSet = 'Lio/github/sevenleo/keystoneprofiles/Props;->set(Ljava/lang/String;Ljava/lang/String;)V'
$setCount = 0
foreach ($f in $smaliFiles) {
    Replace-Literal $f.FullName $oldSet $newSet ([ref]$setCount) | Out-Null
}
$expectedSet = 71
if ($setCount -ne $expectedSet) {
    throw "Transform 1: expected $expectedSet SystemProperties->set replacements, got $setCount"
}

$remainingSet = Count-Literal $oldSet $smaliFiles.FullName
if ($remainingSet -ne 0) {
    throw "Transform 1 assertion failed: $remainingSet SystemProperties->set still remain"
}

$getCount = Count-Literal 'Landroid/os/SystemProperties;->get(' $smaliFiles.FullName
if ($getCount -ne 9) {
    throw "Transform 1 side-effect: expected 9 SystemProperties->get, got $getCount"
}

Write-Host "Transform 1 OK: $setCount property-write sites routed to Props.set"

# ---------- Transform 2: route Util sysfs I/O ----------
$util = Join-Path $root 'smali\com\softwinner\tcorrection\util\Util.smali'
if (-not (Test-Path $util)) { throw "Util.smali not found: $util" }

function Replace-MethodBody([string]$path, [string]$methodName, [string]$newBody, [ref]$done) {
    $content = [System.IO.File]::ReadAllText($path)
    $sig = ".method public static $methodName"
    $idx = $content.IndexOf($sig)
    if ($idx -lt 0) {
        Write-Host "  (skip) $methodName not found"
        $done.Value = 0
        return
    }
    $endIdx = $content.IndexOf('.end method', $idx)
    if ($endIdx -lt 0) { throw "No .end method after $methodName" }
    $endIdx += '.end method'.Length
    $sigEnd = $content.IndexOf("`n", $idx) + 1
    $prefix = $content.Substring(0, $sigEnd)
    $suffix = $content.Substring($endIdx)
    $newContent = $prefix + $newBody.Trim() + "`n" + $suffix
    [System.IO.File]::WriteAllText($path, $newContent)
    $done.Value = 1
}

$writeNew = @'
    .locals 2
    .line 111
    :try_start_0
    invoke-static {p0, p1}, Lio/github/sevenleo/keystoneprofiles/FileIo;->write(Ljava/lang/String;Ljava/lang/String;)Z
    move-result p0
    return p0
    .end method
'@

$readNew = @'
    .locals 5
    const/16 v0, 0x8
    new-array v0, v0, [B
    const/4 v1, -0x1
    .line 158
    :try_start_0
    invoke-static {p0}, Lio/github/sevenleo/keystoneprofiles/FileIo;->readInt(Ljava/lang/String;)I
    move-result v1
    goto :goto_0
    :catch_0
    move-exception p0
    .line 164
    invoke-virtual {p0}, Ljava/io/IOException;->printStackTrace()V
    :goto_0
    return v1
    .end method
'@

$readstrNew = @'
    .locals 5
    const-string v0, ""
    const/16 v1, 0x8
    new-array v1, v1, [B
    .line 141
    :try_start_0
    invoke-static {p0}, Lio/github/sevenleo/keystoneprofiles/FileIo;->read(Ljava/lang/String;)Ljava/lang/String;
    move-object v3, v0
    goto :goto_3
    :catch_0
    move-exception p0
    .line 146
    :goto_1
    invoke-virtual {p0}, Ljava/io/IOException;->printStackTrace()V
    :goto_2
    move-object v3, v0
    :goto_3
    return-object v3
    .end method
'@

$w=0; $r=0; $rs=0
Replace-MethodBody $util 'Write' $writeNew ([ref]$w)
Replace-MethodBody $util 'Read' $readNew ([ref]$r)
Replace-MethodBody $util 'ReadStr' $readstrNew ([ref]$rs)
Write-Host "Transform 2 OK: Write=$w Read=$r ReadStr=$rs (1 = replaced, 0 = skipped)"

# ---------- Transform 3: inject ThemeKit.apply into activity onCreate ----------
$injectLine = '    invoke-static {p0}, Lio/github/sevenleo/keystoneprofiles/ThemeKit;->apply(Landroid/app/Activity;)V'
$injectCount = 0
$patchedFiles = @()

$activityClassNames = @(
    'com/softwinner/tcorrection/projection/ProjectionSettingActivity',
    'com/softwinner/tcorrection/projection/ManuelCorrectionActivity',
    'com/softwinner/tcorrection/projection/RecyclerviewBaseActivity',
    'com/softwinner/tcorrection/projection/AngleActivity',
    'com/softwinner/tcorrection/projection/ZoomActivity',
    'com/softwinner/tcorrection/Trapezoid/TCorrectionActivity'
)

foreach ($className in $activityClassNames) {
    $target = $null
    foreach ($f in $smaliFiles) {
        $c = [System.IO.File]::ReadAllText($f.FullName)
        if ($c -match ".class.* L$className;") { $target = $f; break }
    }
    if ($null -eq $target) {
        Write-Host "  (warn) activity smali not found: $className"
        continue
    }
    $c = [System.IO.File]::ReadAllText($target.FullName)
    if ($c -match 'ThemeKit;->apply') {
        Write-Host "  (skip) already patched: $($target.Name)"
        continue
    }
    $idx = $c.IndexOf('.method ', $c.IndexOf('.class'))
    # find onCreate(Bundle) within the class
    $onCreateIdx = [regex]::Match($c, '\.method\s+(public|protected|private|static\s+)*[^\(]*onCreate\(Landroid/os/Bundle;\)V').Index
    if ($onCreateIdx -lt 0) {
        Write-Host "  (warn) no onCreate(Bundle) in $($target.Name)"
        continue
    }
    $idx = $onCreateIdx
    $endIdx = $c.IndexOf('.end method', $idx)
    if ($endIdx -lt 0) { continue }
    $endIdx += '.end method'.Length
    $methodBody = $c.Substring($idx, $endIdx - $idx)
    # inject right before the first invoke-super ...onCreate within this method
    $superIdx = $methodBody.IndexOf('invoke-super {p0}, Landroid/app/Activity;->onCreate(Landroid/os/Bundle;)V')
    if ($superIdx -lt 0) {
        # try any super.onCreate
        $superIdx = $methodBody.IndexOf('invoke-super {p0}, Landroid/app/Activity;->onCreate')
    }
    if ($superIdx -lt 0) {
        Write-Host "  (warn) no super.onCreate in $($target.Name), injecting at method start"
        $insertPos = $idx
        # go to end of the .method signature line
        $insertPos = $c.IndexOf("`n", $idx) + 1
    } else {
        $insertPos = $idx + $superIdx
    }
    $newContent = $c.Substring(0, $insertPos) + $injectLine + "`n" + $c.Substring($insertPos)
    [System.IO.File]::WriteAllText($target.FullName, $newContent)
    $injectCount++
    $patchedFiles += $target.Name
}

Write-Host "Transform 3 OK: ThemeKit.apply injected into $injectCount onCreate methods:"
foreach ($pf in $patchedFiles) { Write-Host "  $pf" }

# ---------- Transform 4: assertions ----------
$remainingSet2 = Count-Literal $oldSet $smaliFiles.FullName
if ($remainingSet2 -ne 0) { throw "Assertion failed: $remainingSet2 SystemProperties->set remain after patch" }

$getCount2 = Count-Literal 'Landroid/os/SystemProperties;->get(' $smaliFiles.FullName
if ($getCount2 -ne 9) { throw "Assertion failed: $getCount2 SystemProperties->get remain (expected 9)" }

$utilC2 = [System.IO.File]::ReadAllText($util)
$wCalls = [regex]::Matches($utilC2, [regex]::Escape('FileIo;->write(')).Count
$rCalls = [regex]::Matches($utilC2, [regex]::Escape('FileIo;->readInt(')).Count
$rsCalls = [regex]::Matches($utilC2, [regex]::Escape('FileIo;->read(')).Count
if ($wCalls -ne 1 -or $rCalls -ne 1 -or $rsCalls -ne 1) {
    throw "Assertion failed: Util FileIo delegation counts w=$wCalls r=$rCalls rs=$rsCalls"
}

# ---------- Transform 5: guard ProjectorService.initProjectorView (window type 2010 needs system UID) ----------
$proj = Join-Path $root 'smali\com\softwinner\tcorrection\service\ProjectorService.smali'
if (-not (Test-Path $proj)) { throw "Transform 5: ProjectorService.smali not found: $proj" }

$oldLine = '    invoke-direct {p0}, Lcom/softwinner/tcorrection/service/ProjectorService;->initProjectorView()V'
$projContent = [System.IO.File]::ReadAllText($proj)
$eol = if ($projContent.Contains("`r`n")) { "`r`n" } else { "`n" }

# count exact occurrences of the invocation line (all-literal, no regex)
$callCount = 0
$pIdx = 0
while ($true) {
    $p = $projContent.IndexOf($oldLine, $pIdx)
    if ($p -lt 0) { break }
    $callCount++
    $pIdx = $p + $oldLine.Length
}
if ($callCount -ne 1) { throw "Transform 5: expected exactly 1 initProjectorView invocation, got $callCount" }

# replace the single line with the try/catchall-wrapped block (same call preserved)
$newBlock = (
    '    :try_start_mod0',
    $oldLine,
    '    :try_end_mod0',
    '    .catchall {:try_start_mod0 .. :try_end_mod0} :catch_mod0',
    '    :resume_mod0'
) -join $eol
$projContent = $projContent.Replace($oldLine, $newBlock)

# insert the catch handler right before the .end method that closes onCreate
$callIdx = $projContent.IndexOf($oldLine)
if ($callIdx -lt 0) { throw "Transform 5: internal error - invocation lost after patching" }
$endIdx = $projContent.IndexOf('.end method', $callIdx)
if ($endIdx -lt 0) { throw "Transform 5: no .end method after initProjectorView invocation" }
$catchBlock = ":catch_mod0$eol    move-exception v0$eol    goto/16 :resume_mod0$eol$eol"
$projContent = $projContent.Substring(0, $endIdx) + $catchBlock + $projContent.Substring($endIdx)

[System.IO.File]::WriteAllText($proj, $projContent)

# assertions on the written file
$final = [System.IO.File]::ReadAllText($proj)
$guarded = "    :try_start_mod0$eol$oldLine$eol    :try_end_mod0"
if ($final.IndexOf($guarded) -lt 0) {
    throw "Transform 5 assertion failed: initProjectorView invocation not wrapped between :try_start_mod0 and :try_end_mod0"
}

$labelLines = $final -split "`r?`n" | ForEach-Object { $_.Trim() }
foreach ($label in @(':try_start_mod0', ':try_end_mod0', ':catch_mod0', ':resume_mod0')) {
    $n = ($labelLines | Where-Object { $_ -eq $label }).Count
    if ($n -ne 1) { throw "Transform 5 assertion failed: label $label count = $n (expected 1)" }
}

Write-Host "Transform 5 OK: initProjectorView guarded (catchall, v0, resume)"

# ---------- Transform 6: stub writeParcelToFlinger -> FlingerBridge.send ----------
$trapSmali = Join-Path $root 'smali\com\softwinner\tcorrection\trapezoid.1\SetTrapezoid.smali'
if (-not (Test-Path $trapSmali)) { throw "Transform 6: SetTrapezoid.smali not found: $trapSmali" }

$trapContent = [System.IO.File]::ReadAllText($trapSmali)
$flingerSig = '.method private static writeParcelToFlinger([F)V'
$flingerStart = $trapContent.IndexOf($flingerSig)
if ($flingerStart -lt 0) { throw "Transform 6: writeParcelToFlinger signature not found in SetTrapezoid" }
$flingerEnd = $trapContent.IndexOf('.end method', $flingerStart)
if ($flingerEnd -lt 0) { throw "Transform 6: no .end method after writeParcelToFlinger" }
$flingerEnd += '.end method'.Length
$flingerSpan = $trapContent.Substring($flingerStart, $flingerEnd - $flingerStart)

# must still be the ORIGINAL body (transact + keystone mirroring) -> fails loudly on a second run
if (-not $flingerSpan.Contains('Landroid/os/IBinder;->transact')) {
    throw "Transform 6: matched writeParcelToFlinger span lacks IBinder->transact (already patched or drifted?)"
}
if (-not $flingerSpan.Contains('persist.display.keystone_')) {
    throw "Transform 6: matched writeParcelToFlinger span lacks keystone prop mirroring (already patched or drifted?)"
}

$flingerNew = @'
.method private static writeParcelToFlinger([F)V
    .locals 1
    invoke-static {p0}, Lio/github/sevenleo/keystoneprofiles/sys/FlingerBridge;->send([F)V
    return-void
.end method
'@

# split-join: write ONLY inside this one span, everything else preserved verbatim
$trapContent = $trapContent.Substring(0, $flingerStart) + $flingerNew.Trim() + $trapContent.Substring($flingerEnd)
[System.IO.File]::WriteAllText($trapSmali, $trapContent)

# assertions on the written file (transact/keystone live only in this method in this file)
$flingerFinal = [System.IO.File]::ReadAllText($trapSmali)
if ($flingerFinal.Contains('Landroid/os/IBinder;->transact')) {
    throw "Transform 6 assertion failed: IBinder->transact still present in SetTrapezoid"
}
if ($flingerFinal.Contains('persist.display.keystone_')) {
    throw "Transform 6 assertion failed: keystone prop mirroring still present in SetTrapezoid"
}
$sendCalls = [regex]::Matches($flingerFinal, [regex]::Escape('FlingerBridge;->send([F)V')).Count
if ($sendCalls -ne 1) {
    throw "Transform 6 assertion failed: expected exactly 1 FlingerBridge->send, got $sendCalls"
}

Write-Host "Transform 6 OK: writeParcelToFlinger stubbed -> FlingerBridge.send (props mirroring now in bridge)"

Write-Host "ALL TRANSFORMS OK"
Write-Host "  property-write sites routed : $setCount"
Write-Host "  ThemeKit hooks injected     : $injectCount"
