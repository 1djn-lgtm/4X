import importlib.util
import json
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "tools" / "balance" / "simulate.py"
SPEC = importlib.util.spec_from_file_location("empire_balance", SCRIPT)
MODULE = importlib.util.module_from_spec(SPEC)
assert SPEC.loader is not None
SPEC.loader.exec_module(MODULE)


class BalanceTests(unittest.TestCase):
    def test_rules_are_monotonic(self):
        rules = MODULE.load_rules()
        costs = [row["science"] for row in rules["research"]]
        self.assertEqual(costs, sorted(set(costs)))
        self.assertGreaterEqual(len(costs), 15)

    def test_two_city_economy_advances(self):
        result = MODULE.simulate(MODULE.load_rules(), cities=2, turns=60)
        self.assertGreater(result["gold"], 50)
        self.assertGreater(result["science"], 0)
        self.assertGreaterEqual(len(result["technologies"]), 3)

    def test_population_has_cap(self):
        result = MODULE.simulate(MODULE.load_rules(), cities=3, turns=200)
        self.assertLessEqual(result["population"], 18)

    def test_multiple_nations_have_distinct_archetypes(self):
        data = json.loads((ROOT / "tools" / "balance" / "nations.json").read_text(encoding="utf-8"))
        rivals = data["rivals"]
        self.assertGreaterEqual(len(rivals), 3)
        self.assertEqual(len({rival["id"] for rival in rivals}), len(rivals))
        self.assertEqual(len({rival["archetype"] for rival in rivals}), len(rivals))
        self.assertTrue(any(rival["commerce"] >= 80 for rival in rivals))
        self.assertTrue(any(rival["research"] >= 80 for rival in rivals))
        self.assertTrue(any(rival["aggression"] >= 80 for rival in rivals))

    def test_diplomatic_contracts_have_safe_costs_and_durations(self):
        rules = json.loads((ROOT / "tools" / "balance" / "nations.json").read_text(encoding="utf-8"))
        diplomacy = rules["diplomatic_rules"]
        self.assertGreater(diplomacy["trade"]["duration_turns"], 0)
        self.assertGreater(diplomacy["trade"]["gold_per_turn"], 0)
        self.assertGreater(diplomacy["non_aggression"]["duration_turns"], 0)
        self.assertGreater(diplomacy["gift"]["relation_gain"], 0)
        self.assertLessEqual(diplomacy["peace"]["tribute_otherwise"], diplomacy["peace"]["tribute_when_outmatched"])

    def test_android_engine_contains_core_world_systems(self):
        source = (ROOT / "app" / "src" / "main" / "java" / "com" / "empirerise" / "mobile" / "MainActivity.kt").read_text(encoding="utf-8")
        models = (ROOT / "app" / "src" / "main" / "java" / "com" / "empirerise" / "mobile" / "WorldDiplomacy.kt").read_text(encoding="utf-8")
        for marker in (
            "advanceRivalTurns()", "aiExpansionScore(", "signTradeAgreement(",
            "signNonAggression(", "signAlliance(", "declareWar(", "offerPeace(",
            "sendDiplomaticGift(", "siegeNearestCity(", "technologyTree()"
        ):
            self.assertIn(marker, source)
        self.assertIn("object NationCatalog", models)
        self.assertIn("data class RivalNation", models)


if __name__ == "__main__":
    unittest.main()
