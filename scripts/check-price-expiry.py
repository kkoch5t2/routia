#!/usr/bin/env python3
"""Fail when the paid-report price check is close to its hard stop.

ReportBudget.PRICE_CHECKED + PRICE_VALID_DAYS is the last day paid generation works.
Run weekly in CI so the price re-check and release happen before that day.
"""
import datetime
import pathlib
import re
import sys

SOURCE = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/java/app/routia/ReportBudget.java"
WARN_DAYS = int(sys.argv[1]) if len(sys.argv) > 1 else 14

text = SOURCE.read_text(encoding="utf-8")
checked = re.search(r'PRICE_CHECKED\s*=\s*"(\d{4}-\d{2}-\d{2})"', text)
valid = re.search(r'PRICE_VALID_DAYS\s*=\s*(\d+)', text)
if not checked or not valid:
    sys.exit("PRICE_CHECKED / PRICE_VALID_DAYS were not found in ReportBudget.java")

expires = datetime.date.fromisoformat(checked.group(1)) + datetime.timedelta(days=int(valid.group(1)))
left = (expires - datetime.date.today()).days
print(f"Paid generation stops after {expires} ({left} days left); price last checked {checked.group(1)}.")
if left <= WARN_DAYS:
    print(f"::error::Price info expires on {expires} ({left} days left). Re-check prices and release an update (see PUBLICATION.md).")
    sys.exit(1)
