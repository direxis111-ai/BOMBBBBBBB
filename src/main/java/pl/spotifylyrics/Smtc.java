package pl.spotifylyrics;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class Smtc {
    public static volatile long lastOk = 0L;
    private static volatile Process proc;

    private static final String SCRIPT = """
$ErrorActionPreference='Stop'
[Console]::OutputEncoding=[System.Text.Encoding]::UTF8
Add-Type -AssemblyName System.Runtime.WindowsRuntime
$asTask=([System.WindowsRuntimeSystemExtensions].GetMethods()|Where-Object{$_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'})[0]
function Await($op,$type){$m=$asTask.MakeGenericMethod($type);$task=$m.Invoke($null,@($op));$task.Wait(-1)|Out-Null;$task.Result}
[void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]
[void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties,Windows.Media.Control,ContentType=WindowsRuntime]
[void][Windows.Storage.Streams.IRandomAccessStreamWithContentType,Windows.Storage.Streams,ContentType=WindowsRuntime]
$tab=[char]9
$coverKey=''
$coverTries=0
$lastCoverHash=''
$lastSess=$null
$subAt=0
$md5=[System.Security.Cryptography.MD5]::Create()
$coverPath=Join-Path $env:TEMP 'spotifylyrics_cover.img'
$mgr=Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
while($true){
  try{
    $s=$null
    foreach($x in $mgr.GetSessions()){ if($x.SourceAppUserModelId -like '*Spotify*'){ $s=$x; break } }
    if($s -eq $null){ [Console]::Out.WriteLine('NONE') }
    else{
      $nowMs=[DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
      if(-not [object]::ReferenceEquals($s,$lastSess) -and ($nowMs-$subAt) -gt 5000){
        $subAt=$nowMs
        try{ Unregister-Event -SourceIdentifier 'spl_tl' -ErrorAction SilentlyContinue }catch{}
        try{ Register-ObjectEvent -InputObject $s -EventName TimelinePropertiesChanged -SourceIdentifier 'spl_tl' -Action {} | Out-Null }catch{}
        $lastSess=$s
      }
      $p=Await ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
      $t=$s.GetTimelineProperties()
      $playing=($s.GetPlaybackInfo().PlaybackStatus.ToString() -eq 'Playing')
      $lu=$t.LastUpdatedTime.ToUnixTimeMilliseconds()
      $nowMs=[DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
      $pos=$t.Position.TotalMilliseconds
      if($playing){
        $d=$nowMs-$lu
        if($d -lt 0 -or $d -gt 86400000){ $d=0 }
        $pos+=$d
      }
      $dur=($t.EndTime-$t.StartTime).TotalMilliseconds
      $flag=0; if($playing){$flag=1}
      [Console]::Out.WriteLine(('OK',$p.Title,$p.Artist,[int64]$pos,[int64]$dur,$flag,[int64]$lu) -join $tab)
      $key=$p.Artist+'|'+$p.Title
      if($key -ne $coverKey){
        $coverTries++
        $ok=$false
        try{
          if($p.Thumbnail -ne $null){
            $stream=Await ($p.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
            $net=[System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($stream)
            $ms=New-Object System.IO.MemoryStream
            $net.CopyTo($ms)
            $bytes=$ms.ToArray()
            $net.Dispose(); $ms.Dispose()
            if($bytes.Length -gt 0){
              $h=[System.BitConverter]::ToString($md5.ComputeHash($bytes))
              if($h -ne $lastCoverHash -or $coverTries -ge 10){
                [System.IO.File]::WriteAllBytes($coverPath,$bytes)
                $lastCoverHash=$h
                [Console]::Out.WriteLine(('COVER',$key,$coverPath) -join $tab)
                $ok=$true
              }
            }
          }
        }catch{}
        if($ok -or $coverTries -ge 60){ $coverKey=$key; $coverTries=0 }
      }
    }
  }catch{ [Console]::Out.WriteLine('ERR'+$tab+$_.Exception.Message) }
  [Console]::Out.Flush()
  Start-Sleep -Milliseconds 120
}
""";

    private Smtc() {
    }

    public static void start() {
        if (!WindowTitle.supported()) {
            return;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            Process p = proc;
            if (p != null) {
                p.destroy();
            }
        }));
        Thread t = new Thread(Smtc::run, "SpotifyLyrics-SMTC");
        t.setDaemon(true);
        t.start();
    }

    private static void run() {
        while (true) {
            try {
                String line;
                String enc = Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE));
                ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-EncodedCommand", enc);
                pb.redirectErrorStream(true);
                proc = pb.start();
                BufferedReader r = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8));
                while ((line = r.readLine()) != null) {
                    Smtc.handle(line.replace("\ufeff", ""));
                }
            } catch (Exception ignored) {
            }
            try {
                Thread.sleep(5000L);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private static void handle(String line) {
        if (line.startsWith("COVER\t")) {
            String[] p = line.split("\t", -1);
            if (p.length >= 3) {
                SpotifyService.onCover(p[1], p[2]);
            }
            return;
        }
        if (!line.startsWith("OK\t")) {
            return;
        }
        String[] p = line.split("\t", -1);
        if (p.length < 6) {
            return;
        }
        try {
            long pos = Long.parseLong(p[3].trim());
            long dur = Long.parseLong(p[4].trim());
            boolean playing = p[5].trim().equals("1");
            long lu = 0L;
            if (p.length >= 7) {
                try {
                    lu = Long.parseLong(p[6].trim());
                } catch (NumberFormatException ignored) {
                }
            }
            if (dur > 0L) {
                pos = Math.min(pos, dur);
            }
            pos = Math.max(0L, pos);
            lastOk = System.currentTimeMillis();
            SpotifyService.onSmtc(p[1], p[2], pos, dur, playing, lu);
        } catch (NumberFormatException ignored) {
        }
    }
}
