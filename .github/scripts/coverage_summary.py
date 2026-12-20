"""Writes a line and branch coverage table per module from JaCoCo CSV reports (Markdown)."""
import csv
import glob
import os

LINE_MISSED, LINE_COVERED = "LINE_MISSED", "LINE_COVERED"
BRANCH_MISSED, BRANCH_COVERED = "BRANCH_MISSED", "BRANCH_COVERED"


def percent(covered, missed):
    total = covered + missed
    return f"{100 * covered / total:.1f}%" if total else "n/a"


rows = []
totals = {LINE_MISSED: 0, LINE_COVERED: 0, BRANCH_MISSED: 0, BRANCH_COVERED: 0}
for report in sorted(glob.glob("*/target/site/jacoco/jacoco.csv")):
    module = report.split(os.sep)[0]
    sums = dict.fromkeys(totals, 0)
    with open(report, newline="") as handle:
        for line in csv.DictReader(handle):
            for column in sums:
                sums[column] += int(line[column])
    for column in totals:
        totals[column] += sums[column]
    rows.append((module, percent(sums[LINE_COVERED], sums[LINE_MISSED]),
                 percent(sums[BRANCH_COVERED], sums[BRANCH_MISSED])))

print("## Test coverage\n")
print("| Module | Lines | Branches |")
print("|--------|-------|----------|")
for module, lines, branches in rows:
    print(f"| {module} | {lines} | {branches} |")
print(f"| **All** | **{percent(totals[LINE_COVERED], totals[LINE_MISSED])}** "
      f"| **{percent(totals[BRANCH_COVERED], totals[BRANCH_MISSED])}** |")
