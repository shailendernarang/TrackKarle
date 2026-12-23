"""Taps the first on-screen element whose text or description contains the given words."""
import re, subprocess, sys, time
import xml.etree.ElementTree as ET

def dump():
    subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"], capture_output=True)
    return subprocess.run(["adb", "exec-out", "cat", "/sdcard/ui.xml"], capture_output=True, text=True).stdout

def find(xml, needle):
    root = ET.fromstring(xml[xml.index("<"):])
    needle = needle.lower()
    for node in root.iter("node"):
        label = (node.get("text") or "") + " " + (node.get("content-desc") or "")
        if needle in label.lower():
            m = re.findall(r"\d+", node.get("bounds", ""))
            if len(m) == 4:
                x1, y1, x2, y2 = map(int, m)
                return (x1 + x2) // 2, (y1 + y2) // 2
    return None

needle = sys.argv[1]
for attempt in range(8):
    try:
        pos = find(dump(), needle)
    except Exception as e:
        pos = None
    if pos:
        subprocess.run(["adb", "shell", "input", "tap", str(pos[0]), str(pos[1])])
        print(f"tapped '{needle}' at {pos}")
        sys.exit(0)
    time.sleep(1.5)
print(f"could not find '{needle}'")
sys.exit(1)
