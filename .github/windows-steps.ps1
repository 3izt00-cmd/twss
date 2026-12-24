Click 960 833; Start-Sleep 9
Click 960 655; Start-Sleep 4
Click 960 362; Keys "Me"; Start-Sleep 1; Click 960 753; Start-Sleep 25; Shot "home"
# One film to play from this machine itself, put in as if it had been added by hand.
$f = "$env:APPDATA\TWSS\nuvio_addons.properties"; for ($i = 0; $i -lt 60 -and -not (Test-Path $f); $i++) { Start-Sleep 2 }; Start-Sleep 4; "WAITED $i"
Start-Process node -ArgumentList "$PSScriptRoot\player-addon.js" -RedirectStandardOutput "$PWD\shots\addon.txt" -WindowStyle Hidden
Stop-Process -Id $p.Id -Force; Get-Process | Where-Object { $_.Path -eq $exe.FullName } | Stop-Process -Force; Start-Sleep 3
Get-ChildItem "$env:APPDATA\TWSS" | Select-Object -ExpandProperty Name
$f = "$env:APPDATA\TWSS\nuvio_addons.properties"
$t = Get-Content $f; $t = $t | ForEach-Object { if ($_ -like "installed_manifest_urls_1=*") { $_ + "\nhttp\://127.0.0.1\:7011/manifest.json" } else { $_ } }
[System.IO.File]::WriteAllLines($f, $t)
$p = Start-Process $exe.FullName -PassThru -RedirectStandardOutput $log -RedirectStandardError "$PWD\shots\err.txt"
Start-Sleep 25; Shot "again"
Click 960 540; Start-Sleep 15; Shot "again-2"
Click 927 66; Start-Sleep 7; Click 900 211; Keys "The Devil Wears Prada"; Start-Sleep 12; Shot "found"
Click 210 430; Start-Sleep 16; Shot "film"
Click 340 712; Start-Sleep 12; Shot "sources"
Click 1300 212; Start-Sleep 12; Shot "player"
[Mouse]::SetCursorPos(900, 600) | Out-Null; Start-Sleep 1; [Mouse]::SetCursorPos(960, 640) | Out-Null; Start-Sleep 1; Shot "player-controls"
1..4 | ForEach-Object { Start-Sleep 5; Shot "play-$_" }
1..11 | ForEach-Object { Start-Sleep 1; Shot "near-$_" }
# The button itself: one press has to land after the scene.
Click 90 860; Start-Sleep 2; Shot "skipped"; Start-Sleep 5; Shot "skipped-2"
# A scene nobody timed: skip it by hand, let it settle, go back, and it has to be known.
[Mouse]::SetCursorPos(900, 600) | Out-Null; Start-Sleep 1; [Mouse]::SetCursorPos(960, 640) | Out-Null; Start-Sleep 1; Shot "mark-1"
Click 372 988; Start-Sleep 3; Shot "mark-2"
1..12 | ForEach-Object { Start-Sleep 1; Shot "mark-wait-$_" }
1..5 | ForEach-Object { Click 771 507; Start-Sleep 1 }; Start-Sleep 1; Shot "mark-back"; Start-Sleep 3; Shot "mark-back-2"
$social = "$env:APPDATA\TWSS\nuvio_social.properties"; if (Test-Path $social) { Get-Content $social } else { throw "NO SCENE SAVED: the skip button or the by-hand skip did not work" }
Get-Content "$PWD\shots\addon.txt" -Tail 25
Keys "{ESC}"; Start-Sleep 4; Keys "{ESC}"; Start-Sleep 5
[Mouse]::SetCursorPos(1500, 800) | Out-Null; Wheel -480; Start-Sleep 3
Click 218 790; Start-Sleep 12; Shot "person"; [Mouse]::SetCursorPos(1300, 800) | Out-Null; Wheel -480; Start-Sleep 3; Shot "person-2"

# Switched off: no button in the row, none before the scene, and nothing skips.
Get-Process | Where-Object { $_.Path -eq $exe.FullName } | Stop-Process -Force; Start-Sleep 3
$s = "$env:APPDATA\TWSS\nuvio_player_settings.properties"; if (Test-Path $s) { Get-Content $s }
[System.IO.File]::AppendAllText($s, "`nskip_scenes_enabled_1=false`n")
$p = Start-Process $exe.FullName -PassThru -RedirectStandardOutput "$PWD\shots\log2.txt" -RedirectStandardError "$PWD\shots\err2.txt"
Start-Sleep 25; Click 960 540; Start-Sleep 15
Click 927 66; Start-Sleep 7; Click 900 211; Keys "The Devil Wears Prada"; Start-Sleep 12
Click 210 430; Start-Sleep 16; Shot "off-film"
Click 340 712; Start-Sleep 12; Shot "off-sources"
# A row to resume from is above the sources now, so they are lower; it resumes inside the scene marked before.
Click 1300 264; Start-Sleep 10; Shot "off-player"
[Mouse]::SetCursorPos(900, 600) | Out-Null; Start-Sleep 1; [Mouse]::SetCursorPos(960, 640) | Out-Null; Start-Sleep 1; Shot "off-controls"
1..6 | ForEach-Object { Click 771 507; Start-Sleep 1 }; Shot "off-back"
1..14 | ForEach-Object { Start-Sleep 4; if ($_ % 2 -eq 0) { [Mouse]::SetCursorPos(900 + $_, 600) | Out-Null }; Shot "off-$_" }
Get-Content $s
