# /// script
# requires-python = ">=3.10"
# dependencies = ["selenium>=4.29,<5"]
# ///
"""Run against a disposable Compose stack. Each run registers one player."""
import argparse
import secrets
from shutil import which
from uuid import uuid4

from selenium import webdriver
from selenium.webdriver.chrome.service import Service
from selenium.webdriver.common.by import By
from selenium.webdriver.support import expected_conditions as conditions
from selenium.webdriver.support.ui import WebDriverWait


def check_player_journey(url):
    options = webdriver.ChromeOptions()
    options.add_argument("--headless=new")
    options.add_argument("--window-size=1440,1000")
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

        click(".session-logout")
        field("#username").send_keys(email)
        field("#password").send_keys(password)
        click('[type="submit"]')
        assert field(".dashboard__nickname").text.casefold() == character_name.casefold()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("url", help="Frontend URL of the disposable test stack")
    check_player_journey(parser.parse_args().url)
    print("Player journey passed")
