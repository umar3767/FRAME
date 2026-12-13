"""Validate the MASTER 3.1 acceptance inventory without promoting any result."""
import csv
from pathlib import Path


def ids(prefix, count):
    return {f"{prefix}{index:02d}" for index in range(1, count + 1)}


def check(path, expected, status_column, result_column, command_column):
    with Path(path).open(encoding="utf-8-sig", newline="") as source:
        rows = list(csv.DictReader(source, delimiter=";"))
    found = {row["ID"] for row in rows}
    if found != expected or len(rows) != len(found):
        raise ValueError(f"{path}: duplicate or incorrect IDs, missing={expected-found}, extra={found-expected}")
    for row in rows:
        if None in row or None in row.values():
            raise ValueError(f"{path} {row['ID']}: incorrect column count")
        status = row[status_column]
        if status not in {"NOT RUN", "PASS", "FAIL", "BLOCKED", "NOT APPLICABLE", "SKIP"}:
            raise ValueError(f"{path} {row['ID']}: unknown status {status!r}")
        if status in {"PASS", "FAIL", "NOT APPLICABLE"}:
            for field in ("Commit", "Среда", command_column, result_column, "Доказательство"):
                if not row[field].strip():
                    raise ValueError(f"{path} {row['ID']}: {status} lacks {field}")
        elif status in {"BLOCKED", "SKIP"} and not row[result_column].strip():
            raise ValueError(f"{path} {row['ID']}: missing reason")
    print(f"{path}: {len(rows)} unique expected IDs")


if __name__ == "__main__":
    product = ids("D", 10) | ids("V", 12) | ids("A", 11) | ids("L", 10) | ids("S", 9) | {"X01"}
    check("QA_TRACEABILITY.csv", product, "Статус новой редакции", "Результат", "Тест/команда")
    check("QA_AUDIT_CASES.csv", ids("R", 36), "Статус", "Фактический результат", "Команда/тест")
    check("QA_APPROVALS.csv", ids("U", 31), "Статус", "Результат", "Тест/команда")
