# Terra: render a fresh 4K stream loop on this PC and publish it for the server.
# Internally renders 5120x2880 and downscales to 3840x2160 (supersampled edges).
# Tries NVENC (GPU) encode first, falls back to CPU x264 automatically.
# If anything fails, the stream keeps playing the previous loop. Nothing breaks.
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

# single-instance lock: if another run is active, leave quietly
$mtx = New-Object System.Threading.Mutex($false, 'Global\TerraFreshLoop')
if (-not $mtx.WaitOne(0)) { "[$(Get-Date -Format s)] another run active, skipping" | Add-Content publish.log; exit 0 }
$FPS = 30; $DUR = 120
$env:FPS = "$FPS"; $env:DUR = "$DUR"; $env:W = '5120'; $env:H = '2880'

"[$(Get-Date -Format s)] render start (4K pipeline)" | Add-Content publish.log
node render_loop.mjs
if ($LASTEXITCODE -ne 0) { throw 'render failed' }

$VF = "[0:v]scale=3840:2160:flags=lanczos,fps=$FPS,setsar=1,drawtext=fontfile='C\:/Windows/Fonts/arial.ttf':text='Earth live wallpaper Terra - on Google Play':fontsize=32:fontcolor=white@0.10:x=48:y=h-th-36[v]"
$AE = "aevalsrc='0.055*sin(2*PI*55*t)*(0.75+0.25*sin(2*PI*0.031*t)) + 0.038*sin(2*PI*110.4*t)*(0.75+0.25*sin(2*PI*0.047*t+1.3)) + 0.030*sin(2*PI*164.6*t)*(0.72+0.28*sin(2*PI*0.023*t+2.1)) + 0.024*sin(2*PI*221.2*t)*(0.7+0.3*sin(2*PI*0.037*t+0.7)) + 0.012*sin(2*PI*329.6*t)*(0.65+0.35*sin(2*PI*0.019*t+2.8))':s=44100:d=${DUR}[dr]; anoisesrc=color=brown:r=44100:d=${DUR}:a=0.18[b0]; [b0]lowpass=f=420,volume='0.30+0.16*sin(2*PI*0.013*t)':eval=frame[wa]; [dr][wa]amix=inputs=2:duration=longest:normalize=0,alimiter=limit=0.70[a]"

ffmpeg -y -hide_banner -loglevel error -framerate $FPS -i frames/f%05d.jpg -filter_complex "$VF; $AE" -map "[v]" -map "[a]" -shortest -c:v h264_nvenc -preset p5 -rc vbr -cq 19 -b:v 30000k -maxrate 35000k -bufsize 60000k -g 60 -pix_fmt yuv420p -c:a aac -b:a 128k -movflags +faststart loop_new.mp4
if ($LASTEXITCODE -ne 0) {
  "[$(Get-Date -Format s)] NVENC unavailable, falling back to CPU x264" | Add-Content publish.log
  ffmpeg -y -hide_banner -loglevel error -framerate $FPS -i frames/f%05d.jpg -filter_complex "$VF; $AE" -map "[v]" -map "[a]" -shortest -c:v libx264 -preset veryfast -b:v 30000k -maxrate 35000k -bufsize 60000k -g 60 -pix_fmt yuv420p -c:a aac -b:a 128k -movflags +faststart loop_new.mp4
  if ($LASTEXITCODE -ne 0) { throw 'encode failed' }
}

$d = ffprobe -v error -show_entries format=duration -of default=nw=1:nk=1 loop_new.mp4
if ([math]::Abs([double]$d - $DUR) -gt 2) { throw "bad duration: $d" }

$tok = $env:TERRA_GH_TOKEN
if (-not $tok) { throw 'TERRA_GH_TOKEN is not set' }
$H = @{ Authorization = "Bearer $tok"; Accept = 'application/vnd.github+json'; 'X-GitHub-Api-Version' = '2022-11-28' }
$rel = Invoke-RestMethod -Headers $H 'https://api.github.com/repos/i-marx/TerraLive/releases/tags/stream'
$old = $rel.assets | Where-Object name -eq 'terra_stream_latest.mp4'
if ($old) { Invoke-RestMethod -Method DELETE -Headers $H "https://api.github.com/repos/i-marx/TerraLive/releases/assets/$($old.id)" | Out-Null }
$up = "https://uploads.github.com/repos/i-marx/TerraLive/releases/$($rel.id)/assets?name=terra_stream_latest.mp4"
Invoke-RestMethod -Method POST -Headers ($H + @{ 'Content-Type' = 'video/mp4' }) -InFile loop_new.mp4 -Uri $up | Out-Null
"[$(Get-Date -Format s)] published fresh 4K loop ($DUR s, $([math]::Round((Get-Item loop_new.mp4).Length/1MB)) MB)" | Add-Content publish.log
Write-Host 'Published 4K loop. Server picks it up on its next pull and swaps at a loop boundary.'
