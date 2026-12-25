
MAX_TELO = 256 * 1024
MOC_DLOUHE = "Zadání je moc dlouhé, počítač ho nepřijal. Zkrať ho prosím."
NECITELNE = "Počítač požadavku nerozuměl (přišel prázdný nebo poškozený). Zkus to znovu."


class Cesty:
    def __init__(self, cfg, log, sluzby):
        import storyboard_mistne as sbm
        self.cfg = cfg
        self.s = sluzby
        self.sbm = sbm
        sbm.mistni_pis.LOG = log

    def info(self):
        return {"storyboard_mistne_api": self.sbm.API}

    async def h_stav(self, request):
        return self.s.json(await self.s.vlakno(lambda: self.sbm.stav(self.cfg)))

    async def _telo(self, request):
        delka = getattr(request, "content_length", None)
        if isinstance(delka, int) and delka > MAX_TELO:
            return None, self.s.json({"ok": False, "chyba": MOC_DLOUHE}, 413)
        telo, chyba = await self.s.telo_json(request, MAX_TELO)
        if chyba is not None:
            return None, self.s.json({"ok": False, "chyba": NECITELNE}, 400)
        return telo, None

    def _krok(self, funkce):
        async def handler(request):
            telo, chyba = await self._telo(request)
            if chyba is not None:
                return chyba
            return self.s.json(await self.s.vlakno(lambda: funkce(telo, self.cfg, self.s.comfy_url)))
        return handler

    async def h_zaloz(self, request):
        telo, chyba = await self._telo(request)
        if chyba is not None:
            return chyba
        return self.s.json(self.sbm.zaloz(telo, self.cfg, self.s.comfy_url))

    async def h_uloha(self, request):
        return self.s.json(self.sbm.uloha(request.match_info["id"]))

    async def h_zrus(self, request):
        uid = request.match_info["id"]
        return self.s.json(await self.s.vlakno(lambda: self.sbm.zrus(uid)))

    async def h_uvolni(self, request):
        return self.s.json(await self.s.vlakno(self.sbm.uvolni))

    def routy(self, pridej):
        pridej("GET", "/storyboard-mistne/stav", self.h_stav)
        pridej("POST", "/storyboard-mistne/scenar", self._krok(self.sbm.scenar))
        pridej("POST", "/storyboard-mistne/plan", self._krok(self.sbm.plan))
        pridej("POST", "/storyboard-mistne/preklad", self._krok(self.sbm.preklad))
        pridej("POST", "/storyboard-mistne/uloha", self.h_zaloz)
        pridej("GET", "/storyboard-mistne/uloha/{id}", self.h_uloha)
        pridej("POST", "/storyboard-mistne/uloha/{id}/zrus", self.h_zrus)
        pridej("POST", "/storyboard-mistne/uvolni", self.h_uvolni)
