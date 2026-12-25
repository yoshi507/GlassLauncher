import re, subprocess, sys, time
desc = sys.argv[1]
subprocess.run("adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1", shell=True)
xml = subprocess.check_output("adb shell cat /sdcard/ui.xml", shell=True, text=True)
m = re.search(r'content-desc="' + re.escape(desc) + r'"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
if not m:
    m = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"[^>]*content-desc="' + re.escape(desc) + '"', xml)
print(desc, "found" if m else "NOT FOUND", flush=True)
if m:
    x = (int(m.group(1)) + int(m.group(3))) // 2
    y = (int(m.group(2)) + int(m.group(4))) // 2
    subprocess.run(f"adb shell input tap {x} {y}", shell=True)
    time.sleep(3)
