from device_ui import Ui

DISABLES_ANALYTICS = True
# Block Yahoo Finance analytics & tracking stops the SDKs but leaves the manifest permissions in
# place, as the stock app declares them.
KEEPS_AD_PERMISSIONS = True


def run(ui: Ui) -> None:
    # First-run onboarding: three cards, then the cookie consent sheet.
    if ui.find("Get started", timeout=3):
        ui.tap("Get started")
        ui.tap("Continue as guest")
        ui.tap("I’ll do it later")
    if ui.find("Reject all", timeout=5):
        ui.tap("Reject all")
    ui.require("Home")

    # On a clean start the daily brief sheet opens over Home; swipe it down.
    if ui.find("Drag handle", timeout=3):
        width, height = ui.display_size()
        x = str(width // 2)
        ui.device.shell(
            "input", "swipe", x, str(int(height * 0.68)), x, str(int(height * 0.97)), "300"
        )
        ui.settle()
    ui.screenshot("home")
    ui.check(
        "Skip ads: no ad rows on Home",
        not ui.find("ADVERTISEMENT", 2) and not ui.find("Sponsored", 2),
        "an ad row is shown on Home",
    )

    ui.tap("Markets")
    ui.require("Overview")
    ui.screenshot("markets")
    ui.check(
        "Skip ads: no ad rows on Markets",
        not ui.find("ADVERTISEMENT", 2) and not ui.find("Sponsored", 2),
        "an ad row is shown on Markets",
    )

    ui.tap("Account")
    ui.require("App settings")
    ui.screenshot("account")
    ui.check(
        "Hide Plus upsells: no Premium card on Account",
        not ui.find("Yahoo Finance Premium", 2) and not ui.find("Upgrade", 2),
        "the Premium upsell is shown on Account",
    )
