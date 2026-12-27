import os
import re
import subprocess

PRAH_STRIHU = 0.12
PRICHYTIT_S = 0.6
CRF = 14


def _okna():
    return getattr(subprocess, "CREATE_NO_WINDOW", 0) if os.name == "nt" else 0


def _ffmpeg(ff, *args, cas=300):
    return subprocess.run([ff, "-hide_banner", "-nostdin", *args], capture_output=True, timeout=cas, creationflags=_okna())


def info(ff, soubor):
    t = _ffmpeg(ff, "-i", soubor, "-map", "0:v:0", "-c", "copy", "-f", "null", "-").stderr.decode("utf-8", "replace")
    v = re.search(r"Video:.*?(\d{2,5})x(\d{2,5}).*?([\d.]+) fps", t)
    n = re.findall(r"frame=\s*(\d+)", t)
    if not v or not n:
        raise RuntimeError("video nejde přečíst: " + t.strip()[-200:])
    return int(v.group(1)), int(v.group(2)), float(v.group(3)), int(n[-1])


def strihy(ff, soubor):
    p = _ffmpeg(ff, "-i", soubor, "-an", "-vf", f"scale=256:-2,select='gt(scene,{PRAH_STRIHU})',metadata=print:file=-", "-f", "null", "-")
    return [float(x) for x in re.findall(r"pts_time:([\d.]+)", p.stdout.decode("utf-8", "replace"))]


def prichyt(cas, hranice):
    nej = min(hranice, key=lambda h: abs(h - cas), default=None)
    return nej if nej is not None and abs(nej - cas) <= PRICHYTIT_S else cas


def snimek(ff, video, cas, cil):
    _, _, fps, n = info(ff, video)
    cislo = max(0, min(n - 1, round(float(cas) * fps)))
    p = _ffmpeg(ff, "-v", "error", "-y", "-i", video, "-vf", f"select='eq(n,{cislo})',setpts=PTS-STARTPTS", "-frames:v", "1", cil)
    if p.returncode != 0 or not os.path.isfile(cil):
        raise RuntimeError("snímek: " + p.stderr.decode("utf-8", "replace").strip()[-200:])
    return cislo / fps


def vymen(ff, film, zaber, od, do, cil):
    w, h, fps, n = info(ff, film)
    hranice = [0.0, *strihy(ff, film), n / fps]
    a, b = (round(prichyt(float(x), hranice) * fps) for x in (od, do))
    a, b = max(0, a), min(n, b)
    if b - a < 6:
        raise ValueError("vyměňovaný úsek je kratší než čtvrt sekundy")
    _, _, zfps, zn = info(ff, zaber)
    if zn / zfps < (b - a) / fps - 0.06:
        raise ValueError(f"nový záběr má {zn / zfps:.2f} s, úsek k výměně {(b - a) / fps:.2f} s")
    norma = f"fps={fps:g},format=yuv420p,setsar=1"
    kusy, casti = [], []
    if a > 0:
        kusy.append(f"[0:v]trim=end_frame={a},setpts=PTS-STARTPTS,{norma}[p]")
        casti.append("[p]")
    kusy.append(f"[1:v]fps={fps:g},scale={w}:{h}:force_original_aspect_ratio=increase:flags=lanczos,crop={w}:{h},"
                f"tpad=stop=2:stop_mode=clone,trim=end_frame={b - a},setpts=PTS-STARTPTS,format=yuv420p,setsar=1[z]")
    casti.append("[z]")
    if b < n:
        kusy.append(f"[2:v]trim=start_frame={b},setpts=PTS-STARTPTS,{norma}[k]")
        casti.append("[k]")
    p = _ffmpeg(ff, "-v", "error", "-y", "-i", film, "-i", zaber, "-i", film, "-filter_complex",
                ";".join(kusy) + ";" + "".join(casti) + f"concat=n={len(casti)}:v=1:a=0[v]",
                "-map", "[v]", "-map", "0:a?", "-c:v", "libx264", "-crf", str(CRF), "-preset", "slow", "-pix_fmt", "yuv420p",
                "-c:a", "copy", "-movflags", "+faststart", cil, cas=900)
    if p.returncode != 0 or not os.path.isfile(cil):
        raise RuntimeError("ffmpeg: " + p.stderr.decode("utf-8", "replace").strip()[-300:])
    if info(ff, cil)[3] != n:
        os.remove(cil)
        raise RuntimeError("po výměně záběru nesedí počet snímků")
    return a / fps, b / fps
