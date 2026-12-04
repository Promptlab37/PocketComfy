import { adresaWs, clientId, nahledZRamce, type ZpravaWs } from "./comfy";

export type UdalostComfy = { druh: "zprava"; zprava: ZpravaWs } | { druh: "nahled"; blob: Blob };

type Posluchac = (u: UdalostComfy) => void;

const posluchaci = new Set<Posluchac>();
let ws: WebSocket | null = null;
let pokus = 0;
let casovac: ReturnType<typeof setTimeout> | null = null;

function pripoj() {
  if (ws && (ws.readyState === WebSocket.OPEN || ws.readyState === WebSocket.CONNECTING)) return;
  const s = new WebSocket(adresaWs(clientId()));
  s.binaryType = "arraybuffer";
  s.addEventListener("open", () => {
    pokus = 0;
  });
  s.addEventListener("message", (ev: MessageEvent) => {
    let udalost: UdalostComfy | null = null;
    if (ev.data instanceof ArrayBuffer) {
      const blob = nahledZRamce(ev.data);
      if (blob) udalost = { druh: "nahled", blob };
    } else {
      try {
        udalost = { druh: "zprava", zprava: JSON.parse(String(ev.data)) as ZpravaWs };
      } catch {
        udalost = null;
      }
    }
    if (!udalost) return;
    for (const p of posluchaci) p(udalost);
  });
  s.addEventListener("close", () => {
    if (ws === s) ws = null;
    if (posluchaci.size === 0) return;
    pokus += 1;
    casovac = setTimeout(pripoj, Math.min(10_000, 1_000 * pokus));
  });
  ws = s;
}

export function sledujComfy(p: Posluchac): () => void {
  posluchaci.add(p);
  if (casovac) {
    clearTimeout(casovac);
    casovac = null;
  }
  pripoj();
  return () => {
    posluchaci.delete(p);
  };
}
