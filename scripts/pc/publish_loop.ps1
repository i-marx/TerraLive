# Terra: render a fresh stream loop on this PC and publish it for the server to pick up.
# The Hetzner box pulls the published file on its timer and swaps it in at a loop
# boundary, so the stream never freezes. If anything here fails, the stream simply
# keeps playing the previous loop.
#
# Requires once: ffmpeg + node installed, 'npm i puppeteer-core' in this folder,
# and TERRA_GH_TOKEN set to a GitHub token with repo contents access.
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$FPS = 30; $DUR = 120
$env:FPS = "$FPS"; $env:DUR = "$DUR"; $env:W = '1920'; $env:H = '1080'

"[$(Get-Date -Format s)] render start" | Add-Content publish.log
node render_loop.mjs
if ($LASTEXITCODE -ne 0) { throw 'render failed' }

# Same look and sound as the original server build: faint watermark bottom-left,
# deep ambient drone plus filtered brown noise. Drone frequencies divide evenly
# into the loop length, so the audio loops without a click.
$VF = "[0:v]fps=$FPS,setsar=1,drawtext=fontfile='C\:/Windows/Fonts/arial.ttf':text='Earth live wallpaper Terra - on Google Play':fontsize=16:fontcolor=white@0.10:x=24:y=h-th-18[v]"
$AE = "aevalsrc='0.055*sin(2*PI*55*t)*(0.75+0.25*sin(2*PI*0.031*t)) + 0.038*sin(2*PI*110.4*t)*(0.75+0.25*sin(2*PI*0.047*t+1.3)) + 0.030*sin(2*PI*164.6*t)*(0.72+0.28*sin(2*PI*0.023*t+2.1)) + 0.024*sin(2*PI*221.2*t)*(0.7+0.3*sin(2*PI*0.037*t+0.7)) + 0.012*sin(2*PI*329.6*t)*(0.65+0.35*sin(2*PI*0.019*t+2.8))':s=44100:d=${DUR}[dr]; anoisesrc=color=brown:r=44100:d=${DUR}:a=0.18[b0]; [b0]lowpass=f=420,volume='0.30+0.16*sin(2*PI*0.013*t)':eval=frame[wa]; [dr][wa]amix=inputs=2:duration=longest:normalize=0,alimiter=limit=0.70[a]"
ffmpeg -y -hide_banner -loglevel error -framerate $FPS -i frames/f%05d.jpg -filter_complex "$VF; $AE" -map "[v]" -map "[a]" -shortest -c:v libx264 -preset veryfast -b:v 6000k -maxrate 6000k -bufsize 12000k -g 60 -pix_fmt yuv420p -c:a aac -b:a 128k -movflags +faststart loop_new.mp4
if ($LASTEXITCODE -ne 0) { throw 'encode failed' }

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
"[$(Get-Date -Format s)] published fresh loop ($DUR s)" | Add-Content publish.log
Write-Host 'Published. The server picks it up on its next pull and swaps at a loop boundary.'
