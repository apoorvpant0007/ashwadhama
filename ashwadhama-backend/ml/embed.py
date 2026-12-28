"""Refresh the portable app's model from the current export, without network access."""
import json
from pathlib import Path
import sys

root = Path(__file__).resolve().parents[1]
html = Path(sys.argv[1]) if len(sys.argv)>1 else root.parent/"index.html"
data = (root/"src/main/resources/ml/history-patterns.json").read_text(encoding="utf-8").strip()
if json.loads(data)["version"] != "history-patterns-1" or "<" in data:
    raise ValueError("Unrecognized model format")
text = html.read_text(encoding="utf-8")
marker = '<script type="application/json" id="historyModel">'
before, after = text.split(marker)
_, end = after.split("</script>",1)
html.write_text(before+marker+data+"</script>"+end, encoding="utf-8")
print("Embedded history-patterns-1 in",html.name)
