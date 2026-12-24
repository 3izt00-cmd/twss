# Opens the installed app on a real Windows desktop, walks through it with the mouse and keeps pictures.
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
Add-Type @"
using System; using System.Runtime.InteropServices;
public static class Mouse {
  [DllImport("user32.dll")] public static extern bool SetCursorPos(int x, int y);
  [DllImport("user32.dll")] public static extern void mouse_event(uint f, int x, int y, int d, int e);
  [DllImport("user32.dll")] public static extern bool SetProcessDPIAware();
}
"@
[Mouse]::SetProcessDPIAware() | Out-Null
New-Item -ItemType Directory -Force shots | Out-Null
function Shot($name) {
  $b = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds
  $i = New-Object System.Drawing.Bitmap $b.Width, $b.Height
  [System.Drawing.Graphics]::FromImage($i).CopyFromScreen($b.Location, [System.Drawing.Point]::Empty, $b.Size)
  $w = 1280; $s = New-Object System.Drawing.Bitmap $i, $w, ([int]($b.Height * $w / $b.Width))
  $e = [System.Drawing.Imaging.ImageCodecInfo]::GetImageEncoders() | Where-Object MimeType -eq "image/jpeg"
  $q = New-Object System.Drawing.Imaging.EncoderParameters 1; $q.Param[0] = New-Object System.Drawing.Imaging.EncoderParameter ([System.Drawing.Imaging.Encoder]::Quality), 68L
  $m = New-Object System.IO.MemoryStream; $s.Save($m, $e, $q)
  [Console]::Out.WriteLine("PIC $name " + [Convert]::ToBase64String($m.ToArray())); [Console]::Out.WriteLine("SHOT $name $($b.Width)x$($b.Height)")
}
function Click($x, $y) { [Mouse]::SetCursorPos($x, $y) | Out-Null; Start-Sleep -m 250; [Mouse]::mouse_event(2,0,0,0,0); Start-Sleep -m 60; [Mouse]::mouse_event(4,0,0,0,0); Start-Sleep -m 400 }
function Wheel($n) { [Mouse]::mouse_event(0x800,0,0,$n,0); Start-Sleep -m 700 }
function Keys($k) { [System.Windows.Forms.SendKeys]::SendWait($k); Start-Sleep -m 500 }
$exe = Get-ChildItem "$env:LOCALAPPDATA","$env:ProgramFiles" -Recurse -Filter "Thats What She Said.exe" -ErrorAction SilentlyContinue | Select-Object -First 1
"EXE $($exe.FullName)"
$log = "$PWD\shots\out.txt"
$p = Start-Process $exe.FullName -PassThru -RedirectStandardOutput $log -RedirectStandardError "$PWD\shots\err.txt"
Start-Sleep 12; Shot "start"; Start-Sleep 10; Shot "door"
. "$PSScriptRoot\windows-steps.ps1"
"ALIVE $(-not $p.HasExited)"
Get-Process | Where-Object { $_.MainWindowTitle } | Select-Object ProcessName, MainWindowTitle, WorkingSet64 | Format-Table
Get-Content "$PWD\shots\err.txt" -Tail 60

Get-Content $log | Select-String "AdultScenes" | Select-Object -Last 20
Get-Content "$PWD\shots\err.txt" | Select-String "AdultScenes" | Select-Object -Last 20
