"""Opens every screen, the bubble and the keyboard, saves screenshots and fails on any crash."""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

APP = "app.flowtype.dictation"
OUT = "screenshots"


def adb(*args, check=True):
    done = subprocess.run(["adb", *args], capture_output=True, check=check)
    return done.stdout


def shell(command, check=True):
    return adb("shell", command, check=check).decode(errors="replace")


def screenshot(name):
    with open(f"{OUT}/{name}.png", "wb") as file:
        file.write(adb("exec-out", "screencap", "-p"))


def find(text):
    """Centre of the first element showing this text, or None."""
    for _ in range(3):
        shell("uiautomator dump /sdcard/ui.xml", check=False)
        try:
            tree = ET.fromstring(shell("cat /sdcard/ui.xml"))
        except ET.ParseError:
            time.sleep(2)
            continue
        for node in tree.iter("node"):
            if node.get("text") == text:
                left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
                return (left + right) // 2, (top + bottom) // 2
        return None
    return None


def dismiss_system_dialogs():
    """Slow emulators sometimes report that a system app is not responding."""
    button = find("Wait")
    if button:
        shell(f"input tap {button[0]} {button[1]}")


WIDTH, HEIGHT = map(int, re.findall(r"\d+", shell("wm size"))[-2:])


def tap(text, scrolls=8):
    for _ in range(scrolls + 1):
        dismiss_system_dialogs()
        spot = find(text)
        if spot:
            shell(f"input tap {spot[0]} {spot[1]}")
            time.sleep(2)
            return
        shell(f"input swipe {WIDTH // 2} {HEIGHT * 3 // 4} {WIDTH // 2} {HEIGHT // 4} 300")
        time.sleep(1)
    screenshot("missing")
    sys.exit(f"Not on screen: {text}")


def alive(step):
    if not shell(f"pidof {APP}", check=False).strip():
        print(shell("logcat -d -s AndroidRuntime"))
        sys.exit(f"The app is not running after: {step}")
    print(f"ok: {step}")


os.makedirs(OUT, exist_ok=True)
shell("logcat -c", check=False)  # Some old images refuse; it only tidies the log.
for permission in ["RECORD_AUDIO", "POST_NOTIFICATIONS"]:
    shell(f"pm grant {APP} android.permission.{permission}", check=False)
shell(f"appops set {APP} SYSTEM_ALERT_WINDOW allow")

shell(f"am start -W -n {APP}/app.flowtype.ui.MainActivity")
time.sleep(5)
dismiss_system_dialogs()
alive("open the app")
screenshot("1-setup")

for tab in ["History", "Dictionary", "Apps", "Settings"]:
    tap(tab, scrolls=0)
    alive(f"open {tab}")
    screenshot(f"2-{tab.lower()}")

# The tab row has scrolled along, so start again on the first tab.
shell(f"am force-stop {APP}")
shell(f"am start -W -n {APP}/app.flowtype.ui.MainActivity")
time.sleep(5)
tap("Start bubble")
time.sleep(3)
alive("start the bubble")
if "BubbleService" not in shell(f"dumpsys activity services {APP}"):
    sys.exit("The bubble service is not running")
shell("input keyevent KEYCODE_HOME")
time.sleep(3)
screenshot("3-bubble-over-home")
# The bubble starts at x=0, y=600 pixels and is 56 dp wide.
density = int(re.findall(r"\d+", shell("wm density"))[-1])
half = 28 * density // 160
shell(f"input tap {half} {600 + half}")
time.sleep(3)
alive("tap the bubble")
screenshot("4-bubble-tapped")

ime = f"{APP}/app.flowtype.ime.FlowImeService"
shell(f"ime enable {ime}")
shell(f"ime set {ime}")
shell(f"am start -W -n {APP}.test/app.flowtype.testfield.FieldActivity")
time.sleep(5)
dismiss_system_dialogs()
alive("show the voice keyboard")
# uiautomator only reads the app's own window, not the keyboard's, so ask the system.
if "mInputShown=true" not in shell("dumpsys input_method") or "FlowImeService" not in shell("settings get secure default_input_method"):
    screenshot("missing")
    sys.exit("The voice keyboard did not appear")
screenshot("5-keyboard")

shell(f"am start -W -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:{APP}")
time.sleep(4)
screenshot("6-app-info")

crashes = shell("logcat -d -s AndroidRuntime")
if "FATAL EXCEPTION" in crashes and APP in crashes:
    print(crashes)
    sys.exit("The app crashed")
print("All screens opened without a crash")
