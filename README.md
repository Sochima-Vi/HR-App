# Flight Route Data Extractor (Python)

A demo travel-data scraping project using **requests + BeautifulSoup** that simulates scraping paginated flight listings from messy HTML pages, then exports clean structured data to **CSV** and **JSON**.

## Features

- Scrapes flight/travel data from paginated pages
- Handles pagination automatically
- Cleans messy HTML text (extra spaces, mixed currency formatting)
- Produces structured records:
  - `origin`
  - `destination`
  - `price`
  - `time`
- Exports output to:
  - `output/flights.json`
  - `output/flights.csv`

## Project Structure

- `scraper.py` — main scraper script
- `requirements.txt` — dependencies
- `data/mock_pages/` — local mock paginated HTML pages to scrape
- `output/` — generated output files

## Setup

```bash
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
```

## Run

```bash
python scraper.py
```

## Notes

- This project uses local mock pages to safely demonstrate scraping behavior (including pagination and messy HTML cleanup).
- You can adapt `scraper.py` to a real target website by changing the `BASE_URL`, selectors, and pagination logic.
