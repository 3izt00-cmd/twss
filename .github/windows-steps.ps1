Click 960 833; Start-Sleep 9
Click 960 655; Start-Sleep 4
Click 960 362; Keys "Me"; Start-Sleep 1; Click 960 753; Start-Sleep 25; Shot "home"
$f = Start-Process node -ArgumentList "$PSScriptRoot\rooms-friend.mjs" -PassThru -NoNewWindow -RedirectStandardOutput "$PWD\friend.txt" -RedirectStandardError "$PWD\friend-err.txt"
Start-Sleep 6; $code = Get-Content code.txt; "CODE $code"
Click 1071 78; Start-Sleep 5; Shot "me"
Click 250 283; Start-Sleep 4; [Mouse]::SetCursorPos(1100, 800) | Out-Null
1..6 | ForEach-Object { Wheel -720 }; Start-Sleep 2; Shot "you-end"
Click 1000 957; Start-Sleep 4; Shot "room"; "CODE [$code]"
Keys $code; Start-Sleep 5; Shot "typed"
Keys "{ENTER}"; Start-Sleep 5; Shot "joined"; Start-Sleep 6; Shot "after"
"=== FRIEND"; Get-Content friend.txt; Get-Content friend-err.txt
