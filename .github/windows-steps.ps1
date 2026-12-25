Click 960 833; Start-Sleep 9
Click 960 655; Start-Sleep 4
Click 960 362; Keys "Me"; Start-Sleep 1; Click 960 753; Start-Sleep 25; Shot "home"
[Mouse]::SetCursorPos(1300, 800) | Out-Null
1..8 | ForEach-Object { Wheel -720; Start-Sleep 5; Shot "rows-$_" }
