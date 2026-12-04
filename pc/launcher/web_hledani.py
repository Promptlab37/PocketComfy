
import html
import re
import urllib.parse
import urllib.request
from html.parser import HTMLParser

PROHLIZEC = ("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) "
             "Chrome/130.0 Safari/537.36")
MAX_STRANKA = 8000
MAX_STAZENI = 3 * 1024 * 1024


def _get(url, timeout=15):
    req = urllib.request.Request(url, headers={"User-Agent": PROHLIZEC, "Accept-Language": "cs,en;q=0.8"})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        typ = r.headers.get("Content-Type", "")
        data = r.read(MAX_STAZENI)
        kodovani = r.headers.get_content_charset() or "utf-8"
    return data.decode(kodovani, "replace"), typ


_VYSLEDEK = re.compile(r'class="result__a"[^>]*href="([^"]+)"[^>]*>(.*?)</a>', re.S)
_URYVEK = re.compile(r'class="result__snippet"[^>]*>(.*?)</a>', re.S)
_ZNACKY = re.compile(r"<[^>]+>")


def _cisty(t):
    return html.unescape(_ZNACKY.sub("", t)).strip()


def hledej(dotaz, pocet=6):
    q = urllib.parse.urlencode({"q": dotaz, "kl": "cz-cs"})
    text, _ = _get("https://html.duckduckgo.com/html/?" + q)
    odkazy = _VYSLEDEK.findall(text)
    uryvky = _URYVEK.findall(text)
    vysledky = []
    for i, (href, nazev) in enumerate(odkazy):
        href = html.unescape(href)
        if "duckduckgo.com/l/" in href:
            cil = urllib.parse.parse_qs(urllib.parse.urlparse(href).query).get("uddg", [""])[0]
        else:
            cil = href
        if cil.startswith("//"):
            cil = "https:" + cil
        if not cil.startswith("http") or "duckduckgo.com/y.js" in cil:
            continue
        vysledky.append({"nazev": _cisty(nazev), "url": cil, "uryvek": _cisty(uryvky[i]) if i < len(uryvky) else ""})
        if len(vysledky) >= pocet:
            break
    return vysledky


class _Text(HTMLParser):
    VYNECHAT = {"script", "style", "noscript", "nav", "footer", "header", "aside", "form", "svg", "iframe"}
    BLOKY = {"p", "div", "br", "li", "h1", "h2", "h3", "h4", "h5", "tr", "section", "article"}

    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.casti = []
        self.vynech = 0
        self.titulek = ""
        self._v_titulku = False

    def handle_starttag(self, tag, attrs):
        if tag in self.VYNECHAT:
            self.vynech += 1
        elif tag == "title" and not self.vynech and not self.titulek:
            self._v_titulku = True
        elif tag in self.BLOKY:
            self.casti.append("\n")

    def handle_endtag(self, tag):
        if tag in self.VYNECHAT and self.vynech:
            self.vynech -= 1
        elif tag == "title":
            self._v_titulku = False

    def handle_data(self, data):
        if self._v_titulku:
            self.titulek += data
        elif not self.vynech:
            self.casti.append(data)


def stranka(url, max_znaku=MAX_STRANKA):
    if not re.match(r"^https?://", url or ""):
        raise ValueError("adresa musí začínat http:// nebo https://")
    obsah, typ = _get(url)
    if typ and not any(t in typ for t in ("text/", "html", "xml", "json")):
        raise ValueError(f"stránka není text ({typ.split(';')[0]})")
    p = _Text()
    p.feed(obsah)
    text = "".join(p.casti)
    text = re.sub(r"[ \t\r\f\v]+", " ", text)
    text = re.sub(r"\n\s*\n+", "\n\n", text).strip()
    zkraceno = len(text) > max_znaku
    return {"url": url, "titulek": p.titulek.strip(), "text": text[:max_znaku] + (" …" if zkraceno else "")}
