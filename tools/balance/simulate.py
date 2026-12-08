#!/usr/bin/env python3
"""Offline balance checks and economy simulator for Empire: Rise.

Run:
    python3 tools/balance/simulate.py
    python3 tools/balance/simulate.py --cities 3 --turns 80
"""
from __future__ import annotations

import argparse
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RULES = ROOT / "tools" / "balance" / "balance.json"


def load_rules() -> dict:
    data = json.loads(RULES.read_text(encoding="utf-8"))
    assert data["version"] == 1
    assert data["costs"]["settler"] > data["costs"]["warrior"]
    assert data["growth"]["population_cap"] >= 1
    thresholds = [item["science"] for item in data["research"]]
    assert thresholds == sorted(set(thresholds)), "Research costs must rise strictly"
    return data


def simulate(rules: dict, cities: int, turns: int) -> dict:
    income = rules["turn_income"]
    growth = rules["growth"]
    population = [1] * cities
    gold = 50
    food = 0
    science = 0
    unlocked = []
    milestones = []

    for turn in range(1, turns + 1):
        gold += cities * income["gold_per_city"]
        food += cities * income["food_per_city"]
        science += cities * income["science_per_city"]

        threshold = sum(population) * growth["food_per_population"]
        if population and food >= threshold:
            food -= threshold
            population = [min(growth["population_cap"], value + 1) for value in population]
            milestones.append({"turn": turn, "event": "population_growth", "population": sum(population)})

        for tech in rules["research"]:
            if tech["name"] not in unlocked and science >= tech["science"]:
                unlocked.append(tech["name"])
                milestones.append({"turn": turn, "event": "research", "name": tech["name"]})

    return {
        "cities": cities,
        "turns": turns,
        "gold": gold,
        "food": food,
        "science": science,
        "population": sum(population),
        "technologies": unlocked,
        "milestones": milestones,
    }


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cities", type=int, default=2)
    parser.add_argument("--turns", type=int, default=60)
    args = parser.parse_args()
    if args.cities < 1 or args.cities > 20 or args.turns < 1 or args.turns > 1000:
        parser.error("cities must be 1..20 and turns must be 1..1000")
    result = simulate(load_rules(), args.cities, args.turns)
    print(json.dumps(result, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
