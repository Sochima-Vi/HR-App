import csv
import json
import re
from pathlib import Path
from urllib.parse import urljoin

import requests
from bs4 import BeautifulSoup


BASE_DIR = Path(__file__).resolve().parent
MOCK_DIR = BASE_DIR / "data" / "mock_pages"
OUTPUT_DIR = BASE_DIR / "output"
START_PAGE = MOCK_DIR / "page1.html"


def clean_text(value: str) -> str:
    """Normalize whitespace and trim text."""
    if not value:
        return ""
    return re.sub(r"\s+", " ", value).strip()


def clean_price(value: str) -> str:
    """
    Clean messy price formats while preserving currency symbol/code and amount.
    Examples:
      ' USD  540.00 ' -> 'USD 540.00'
      '$  430' -> '$ 430'
      'NGN  210,500' -> 'NGN 210,500'
    """
    value = clean_text(value)
    return value


def parse_flight_card(card) -> dict:
    origin = clean_text(card.select_one(".origin").get_text(" ", strip=True)) if card.select_one(".origin") else ""
    destination = clean_text(card.select_one(".destination").get_text(" ", strip=True)) if card.select_one(".destination") else ""
    price_raw = card.select_one(".price").get_text(" ", strip=True) if card.select_one(".price") else ""
    time_value = clean_text(card.select_one(".time").get_text(" ", strip=True)) if card.select_one(".time") else ""

    return {
        "origin": origin,
        "destination": destination,
        "price": clean_price(price_raw),
        "time": time_value,
    }


def fetch_page_content(url: str) -> str:
    """
    Fetch page content from either:
    - local file path (file:// or plain path)
    - http/https URL with requests
    """
    if url.startswith("http://") or url.startswith("https://"):
        response = requests.get(url, timeout=20)
        response.raise_for_status()
        return response.text

    if url.startswith("file://"):
        file_path = Path(url.replace("file://", ""))
    else:
        file_path = Path(url)

    return file_path.read_text(encoding="utf-8")


def resolve_next_url(current_url: str, next_href: str) -> str:
    """Resolve next URL for local paths or web URLs."""
    if current_url.startswith("http://") or current_url.startswith("https://"):
        return urljoin(current_url, next_href)

    current_path = Path(current_url.replace("file://", "")) if current_url.startswith("file://") else Path(current_url)
    return str((current_path.parent / next_href).resolve())


def scrape_paginated_flights(start_url: str) -> list:
    flights = []
    visited = set()
    next_url = start_url

    while next_url and next_url not in visited:
        visited.add(next_url)
        html = fetch_page_content(next_url)
        soup = BeautifulSoup(html, "lxml")

        cards = soup.select(".flight-card")
        for card in cards:
            record = parse_flight_card(card)
            # Keep only records with core fields present
            if record["origin"] and record["destination"] and record["price"] and record["time"]:
                flights.append(record)

        next_link = soup.select_one(".pagination .next")
        if next_link and next_link.get("href"):
            next_url = resolve_next_url(next_url, next_link["href"])
        else:
            next_url = None

    return flights


def save_json(data: list, path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)


def save_csv(data: list, path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=["origin", "destination", "price", "time"])
        writer.writeheader()
        writer.writerows(data)


def main():
    start_url = str(START_PAGE.resolve())
    flights = scrape_paginated_flights(start_url)

    json_path = OUTPUT_DIR / "flights.json"
    csv_path = OUTPUT_DIR / "flights.csv"

    save_json(flights, json_path)
    save_csv(flights, csv_path)

    print(f"Scraped {len(flights)} flight records.")
    print(f"JSON saved to: {json_path}")
    print(f"CSV saved to: {csv_path}")


if __name__ == "__main__":
    main()
