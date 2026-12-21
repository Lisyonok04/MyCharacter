# /// script
# requires-python = ">=3.10"
# dependencies = ["selenium>=4.29,<5"]
# ///
"""Run against a disposable Compose stack. Each run registers one player."""
import argparse
import os
import secrets
from pathlib import Path
from shutil import which
from uuid import uuid4

from selenium import webdriver
from selenium.webdriver.chrome.service import Service
from selenium.webdriver.common.by import By
from selenium.webdriver.support import expected_conditions as conditions
from selenium.webdriver.support.ui import WebDriverWait


def check_player_journey(url, demo=False):
    options = webdriver.ChromeOptions()
    options.add_argument("--headless=new")
    options.add_argument("--window-size=1440,1000")
    if pin := os.getenv("TEST_WEB_SPKI"):
        options.add_argument("--ignore-certificate-errors-spki-list=" + pin)
    email = f"player-{uuid4().hex[:12]}@example.test"
    character_name = "Рагнар"
    password = secrets.token_urlsafe(24)

    chromium = which("chromium")
    if chromium:
        options.binary_location = chromium
    with webdriver.Chrome(options=options, service=Service(which("chromedriver"))) as browser:
        wait = WebDriverWait(browser, 20)

        def field(selector):
            return wait.until(conditions.visibility_of_element_located((By.CSS_SELECTOR, selector)))

        def click(selector):
            wait.until(conditions.element_to_be_clickable((By.CSS_SELECTOR, selector))).click()

        browser.get(url)
        if demo:
            account = Path(".secure/demo")
            login = field("#username")
            if not pin or not browser.current_url.startswith("https://localhost:8443/realms/mycharacter/"):
                raise RuntimeError("Demo credentials require the pinned local Keycloak")
            login.send_keys((account / "username").read_text())
            field("#password").send_keys((account / "password").read_text())
            click('[type="submit"]')
            nickname = "путник"
            assert nickname in field(".dashboard__nickname").text.lower()
            field(".quest-list__tab")
            return

        click("#kc-registration a")
        field('[name="characterName"]')
        assert not browser.find_elements(
            By.CSS_SELECTOR, '[name="firstName"], [name="lastName"], [name="username"], [name="nickname"]'
        )
        for name, value in {
            "email": email, "characterName": character_name,
            "password": password, "password-confirm": password,
        }.items():
            field(f'[name="{name}"]').send_keys(value)
        click('[type="submit"]')
        assert character_name in field(".onboarding__intro").text
        browser.refresh()
        assert character_name in field(".onboarding__intro").text
        click(".category-card")
        click(".onboarding__submit")
        expected_reward = field(".quest-item__xp").text
        click(".quest-item__btn")
        assert field(".xp-toast__amount").text == expected_reward

        browser.refresh()
        field(".dashboard__nickname")
        click(".quest-list__tab:last-child")
        assert field(".quest-item--done .quest-item__xp").text == expected_reward

        if pin:
            violations = [e for e in browser.get_log("browser") if "Content Security Policy" in e["message"]]
            assert not violations, "CSP blocked application resources"

        click(".session-logout button")
        field("#username").send_keys(email)
        field("#password").send_keys(password)
        click('[type="submit"]')
        assert field(".dashboard__nickname").text.casefold() == character_name.casefold()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("url", help="Frontend URL of the disposable test stack")
    parser.add_argument("--demo", action="store_true", help="Check login for an existing demo player")
    args = parser.parse_args()
    check_player_journey(args.url, args.demo)
    print("Player journey passed")
