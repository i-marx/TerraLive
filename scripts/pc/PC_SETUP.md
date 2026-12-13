# PC fresh-loop pipeline (one-time setup)

The Hetzner box already pulls \`terra_stream_latest.mp4\` from the stream release
every 30 minutes and swaps it into the live loop at a loop boundary (freeze-free).
These steps make this PC render and publish that file on a schedule.

1. Install tools (admin PowerShell):
   winget install -e --id Gyan.FFmpeg
   winget install -e --id OpenJS.NodeJS.LTS

2. Get the scripts (new PowerShell window so PATH is fresh):
   mkdir C:\terra-pc; cd C:\terra-pc
   curl.exe -L -o render_loop.mjs https://raw.githubusercontent.com/i-marx/TerraLive/main/scripts/pc/render_loop.mjs
   curl.exe -L -o publish_loop.ps1 https://raw.githubusercontent.com/i-marx/TerraLive/main/scripts/pc/publish_loop.ps1
   npm init -y; npm i puppeteer-core

3. Token (same one used for repo work; PowerShell, once):
   setx TERRA_GH_TOKEN "YOUR_GITHUB_TOKEN"

4. Test run (new window; takes roughly 10-25 min depending on GPU):
   powershell -NoProfile -ExecutionPolicy Bypass -File C:\terra-pc\publish_loop.ps1
   Success = "Published." and a fresh timestamp on the stream release asset.

5. Schedule hourly (admin PowerShell):
   schtasks /Create /TN TerraFreshLoop /TR "powershell -NoProfile -ExecutionPolicy Bypass -File C:\terra-pc\publish_loop.ps1" /SC HOURLY /F

Optional, tighter pickup (server, via ssh): change the pull timer from 30min to 10min:
   sed -i 's/OnUnitActiveSec=30min/OnUnitActiveSec=10min/' /etc/systemd/system/terra-pull.timer && systemctl daemon-reload && systemctl restart terra-pull.timer

Notes
- If the PC is off or a run fails, the stream keeps looping the last good render. Nothing breaks.
- Loop is 120 s, one full globe rotation, 1920x1080 at 30 fps, same watermark and ambient audio as before.
- publish.log in C:\terra-pc records every run.

## Silent scheduling (current setup)

The task runs through a hidden launcher so no window flashes:

    Set-Content C:\terra-pc\run_hidden.vbs 'CreateObject("WScript.Shell").Run "powershell -NoProfile -ExecutionPolicy Bypass -File C:\terra-pc\publish_loop.ps1", 0, False'
    schtasks /Create /TN TerraFreshLoop /TR "wscript.exe C:\terra-pc\run_hidden.vbs" /SC MINUTE /MO 30 /F

Cadence: every 30 minutes while logged in; server pull timer at 10 minutes.
publish.log shows one "published fresh loop" line per successful run.
