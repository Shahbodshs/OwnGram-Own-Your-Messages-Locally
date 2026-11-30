"""Fetch pinned build dependencies. Keep the resulting checkout private until reviewed."""
import configparser
import shutil
import subprocess
import tempfile
from pathlib import Path

root = Path(__file__).resolve().parent
def git(directory, *args):
    subprocess.run(["git", "-C", str(directory), *args], check=True)

def fetch(directory, url, revision):
    directory.mkdir(parents=True, exist_ok=True)
    git(directory, "init", "-q")
    git(directory, "fetch", "--depth=1", url, revision)
    git(directory, "checkout", "-q", "--detach", "FETCH_HEAD")
    actual = subprocess.check_output(["git", "-C", str(directory), "rev-parse", "HEAD"], text=True).strip()
    if actual != revision:
        raise RuntimeError("Unexpected dependency revision")

config = configparser.ConfigParser()
config.read(root / ".gitmodules")
urls = {section["path"]: section["url"] for section in config.values() if "path" in section}
for line in (root / "submodule-pins.tsv").read_text().splitlines():
    name, pin = line.split("\t")
    location = root / name
    fetch(location, urls[name], pin)
    git(location, "submodule", "update", "--init", "--recursive")

with tempfile.TemporaryDirectory() as scratch:
    original = Path(scratch)
    fetch(original, "https://github.com/TelegramMessenger/Telegram-Android.git",
          "21f7d109da6ab3506c9e9577f98c6a38771ab335")
    for source in original.rglob("*.a"):
        if source.is_file():
            target = root / source.relative_to(original)
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(source, target)
