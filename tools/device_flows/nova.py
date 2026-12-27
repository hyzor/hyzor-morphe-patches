import re

from device_ui import Ui


def run(ui: Ui) -> None:
    ui.skip("the home screen, which needs Nova as the default launcher")
    ui.skip("telemetry and the removed permissions")
    ui.device.shell("am", "start", "-W", "-n", f"{ui.package}/.preferences.SettingsActivity")
    # The version row is right above this one. The unpatched app calls itself Nova Launcher there.
    ui.scroll_to("Select default launcher")
    ui.screenshot("version")
    prime = [node for node in ui.screen() if re.match(r"Nova Prime \d", node.text)]
    ui.check("version row says Nova Prime", prime, "it doesn't")
