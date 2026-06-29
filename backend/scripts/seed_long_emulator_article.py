#!/usr/bin/env python3
from __future__ import annotations

import json

from app.smoke_fixtures import seed_long_emulator_article


if __name__ == "__main__":
    print(json.dumps(seed_long_emulator_article(), indent=2, sort_keys=True))
