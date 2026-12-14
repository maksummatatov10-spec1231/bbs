#!/usr/bin/env python3
"""Write stable per-scenario metadata for the BBS client smoke evidence."""

import hashlib
import json
import os
import struct
import sys
from pathlib import Path


def describe(path: str, relative_path: str):
    image_path = Path(path)
    if not image_path.is_file():
        return None
    image = image_path.read_bytes()
    width, height = struct.unpack(">II", image[16:24])
    return {
        "path": relative_path,
        "sha256": hashlib.sha256(image).hexdigest(),
        "width": width,
        "height": height,
        "bytes": len(image),
    }


def base(stage: str, scenario: str, logs: list[str], screenshot: dict | None):
    return {
        "schema_version": 1,
        "stage": stage,
        "scenario": scenario,
        "source_commit": os.environ["GITHUB_SHA"],
        "workflow_run_id": os.environ["GITHUB_RUN_ID"],
        "workflow_run_url": f"https://github.com/{os.environ['GITHUB_REPOSITORY']}/actions/runs/{os.environ['GITHUB_RUN_ID']}",
        "minecraft": "1.21.11",
        "java": "21",
        "backend": "OpenGL / Mesa llvmpipe via Xvfb",
        "result": os.environ["FEATURE_TEST_RESULT"],
        "logs": logs,
        "screenshot": screenshot,
        "renderer_is_vulkan": False,
        "visual_review": "pending human inspection" if screenshot else "no screenshot; inspect attached logs",
    }


case = sys.argv[1]
screenshot_path = sys.argv[2]
output_path = Path(sys.argv[-1])

if case == "f1":
    screenshot = describe(screenshot_path, "ci-evidence/functions/F1/replay-list-actor-toggle-opengl-854x480.png")
    data = base("F1", "replay-list-actor-toggle", [
        "ci-evidence/functions/F1/actor-toggle-client.log",
        "ci-evidence/functions/F1/actor-toggle-minecraft.log",
    ], screenshot)
    data["expected"] = "Replay list shows actor toggle; CI toggles multiple selected replays off and on, verifies actor-pickup remains available, and checks replay property enabled/rename fan-out and distinct-content duplication."
elif case == "f2":
    screenshot = describe(screenshot_path, "ci-evidence/functions/F2/replay-list-multi-selection-actor-control-opengl-854x480.png")
    keyframe = describe(sys.argv[3], "ci-evidence/functions/F2/replay-keyframe-editor-opengl-854x480.png")
    navigation = describe(sys.argv[4], "ci-evidence/functions/F2/replay-ui-close-reopen-opengl-854x480.png")
    data = base("F2", "replay-list-multi-selection-actor-control", [
        "ci-evidence/functions/F2/replay-list-multi-selection-client.log",
        "ci-evidence/functions/F2/replay-list-multi-selection-minecraft.log",
    ], screenshot)
    data["expected"] = "F2 checks replay selection and actor/enable/rename/duplicate/pickup; multi-clip copy/paste, anchored timeline zoom, keyframe create/edit, runner loop/pause, compressed save/reload with UI rebind, and real BBS UI close/reopen followed by restored playback. Primary screenshot captures playback; additional screenshots capture the paused keyframe editor and the reopened BBS dashboard."
    data["additional_screenshots"] = [image for image in (keyframe, navigation) if image]
elif case == "model-preview":
    screenshot = describe(screenshot_path, "ci-evidence/vulkan/V3/model-preview-opengl-854x480.png")
    data = base("V3", "model-preview-gpu-texture-bridge", [
        "ci-evidence/vulkan/V3/model-preview-client.log",
        "ci-evidence/vulkan/V3/model-preview-minecraft.log",
    ], screenshot)
    data["fixture"] = {"model": "assets/bbs/assets/models/player/steve"}
    data["expected"] = "The visible Model Editor selects its model-geometry page, loads player/steve, explicitly runs the preview target before GUI recording (the title-screen fixture has no world-render callback), then exercises the deferred GUI texture-Identifier blit and checks colorful pixels inside the main viewport region plus screenshot dimensions."
elif case == "particle-preview":
    screenshot = describe(screenshot_path, "ci-evidence/vulkan/V3/particle-preview-opengl-854x480.png")
    data = base("V3", "vanilla-particle-preview-typed-atlas", [
        "ci-evidence/vulkan/V3/particle-preview-client.log",
        "ci-evidence/vulkan/V3/particle-preview-minecraft.log",
    ], screenshot)
    data["fixture"] = {"particles": ["minecraft:happy_villager", "minecraft:flame", "minecraft:smoke", "minecraft:block", "minecraft:lava"]}
    data["expected"] = "The real particle-type list resolves five vanilla sprites and the framebuffer pixel probe requires every icon row to be visibly drawn through deferred GUI texture Identifiers; no GL texture ID adaptation is used."
else:
    raise SystemExit(f"unsupported manifest case: {case}")

output_path.parent.mkdir(parents=True, exist_ok=True)
output_path.write_text(json.dumps(data, indent=2) + "\n")
