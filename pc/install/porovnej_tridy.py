import json, sys, urllib.request

url, classes_json, vystup = sys.argv[1], sys.argv[2], sys.argv[3]
info = json.loads(urllib.request.urlopen(url.rstrip("/") + "/object_info", timeout=120).read())
mam = set(info.keys())
chci = json.load(open(classes_json, encoding="utf-8"))
chybi = sorted(t for t in chci if t not in mam)
with open(vystup, "w", encoding="utf-8") as f:
    f.write("\n".join(chybi))
print(f"tříd na serveru: {len(mam)}, appka potřebuje: {len(chci)}, chybí: {len(chybi)}")
if chybi:
    print("CHYBÍ: " + ", ".join(chybi))
sys.exit(1 if chybi else 0)
