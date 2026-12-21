# /// script
# requires-python = ">=3.10"
# dependencies = ["selenium>=4.29,<5"]
# ///
"""Run against a disposable Compose stack. Each run registers one player."""
import argparse
import secrets
import subprocess
import time
from shutil import which
from uuid import uuid4

from selenium import webdriver
from selenium.webdriver.chrome.service import Service
from selenium.webdriver.common.by import By
from selenium.webdriver.support import expected_conditions as conditions
from selenium.webdriver.support.ui import WebDriverWait


def check_recovery(browser, project, click, wait):
    """Stop only an explicitly selected disposable worker and restart its broker."""
    def compose(*args):
        return subprocess.check_output(["docker", "compose", "-p", project, *args], text=True)

    def ready():
        rows = compose("exec", "-T", "rabbitmq", "rabbitmqctl", "-q", "list_queues",
                       "-p", "game", "name", "messages_ready").splitlines()
        return any(row.split() == ["commands", "1"] for row in rows)

    try:
        compose("stop", "backend")
        click(".quest-item__btn")
        wait.until(lambda b: b.execute_script(
            "return Object.keys(sessionStorage).some(k => k.startsWith('pending-operation:'))"))
        wait.until(lambda _: ready())
        assert not browser.find_elements(By.CSS_SELECTOR, ".xp-toast__amount")
        compose("restart", "rabbitmq")
        compose("up", "-d", "--wait", "--no-deps", "rabbitmq")
        assert ready(), "Command did not survive broker restart"
        browser.refresh()
        wait.until(lambda b: b.find_elements(By.CSS_SELECTOR, ".session-logout"))
        time.sleep(1)
        assert not browser.find_elements(By.CSS_SELECTOR, ".quest-item--done")
    finally:
        compose("start", "backend")


def check_player_journey(url, recovery_project=None):
    options = webdriver.ChromeOptions()
    options.add_argument("--headless=new")
    options.add_argument("--window-size=1440,1000")
    username = "player-" + uuid4().hex[:12]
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
        field('[name="email"]')
        assert not browser.find_elements(By.CSS_SELECTOR, '[name="firstName"], [name="lastName"]')
        for name, value in {
            "email": username + "@example.test",
            "username": username, "password": password, "password-confirm": password,
        }.items():
            field(f'[name="{name}"]').send_keys(value)
        click('[type="submit"]')
        field('[name="nickname"]').send_keys(username)
        field('[name="characterName"]').send_keys("Путник")
        click(".auth__submit")
        click(".category-card")
        click(".onboarding__submit")
        expected_reward = field(".quest-item__xp").text
        if recovery_project:
            check_recovery(browser, recovery_project, click, wait)
            field(".dashboard__nickname")
        else:
            click(".quest-item__btn")
            assert field(".xp-toast__amount").text == expected_reward

        browser.refresh()
        field(".dashboard__nickname")
        click(".quest-list__tab:last-child")
        assert field(".quest-item--done .quest-item__xp").text == expected_reward

        click(".session-logout")
        field("#username").send_keys(username)
        field("#password").send_keys(password)
        click('[type="submit"]')
        assert username in field(".dashboard__nickname").text.lower()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("url", help="Frontend URL of the disposable test stack")
    parser.add_argument("--recovery-project", help="Disposable Compose project to stop and restart during a quest")
    args = parser.parse_args()
    check_player_journey(args.url, args.recovery_project)
    print("Player journey passed")
