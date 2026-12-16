"""Verify that Compose detects an unhealthy app image and can restore the prior image."""

from __future__ import annotations

import os
from pathlib import Path
import subprocess
import tempfile
import time


ROOT = Path(__file__).resolve().parents[1]
CONTAINER = "paylink-backend"


def run(arguments: list[str], *, env: dict[str, str] | None = None, check: bool = True) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        arguments,
        cwd=ROOT,
        env=env,
        check=check,
        text=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        timeout=180,
    )


def health_status() -> str:
    result = run(["docker", "inspect", "--format={{.State.Health.Status}}", CONTAINER], check=False)
    return result.stdout.strip() if result.returncode == 0 else "missing"


def wait_for_health(expected: str, timeout_seconds: int) -> bool:
    deadline = time.monotonic() + timeout_seconds
    while time.monotonic() < deadline:
        if health_status() == expected:
            return True
        time.sleep(2)
    return False


def compose_up(extra_files: list[Path], env: dict[str, str]) -> None:
    arguments = ["docker", "compose", "-f", "docker-compose.yml"]
    for path in extra_files:
        arguments.extend(["-f", str(path)])
    arguments.extend(["up", "-d", "--no-deps", "--no-build", "--force-recreate", "app"])
    run(arguments, env=env)


def main() -> None:
    if not wait_for_health("healthy", 90):
        raise RuntimeError("Expected the running app container to become healthy before starting rollback")

    original_health = health_status()
    if original_health != "healthy":
        raise RuntimeError(f"Expected the running app container to be healthy, got {original_health!r}")

    original_image = run(["docker", "inspect", "--format={{.Config.Image}}", CONTAINER]).stdout.strip()
    if not original_image:
        raise RuntimeError("Could not determine the running app image")

    candidate_image = f"paylink-rollback-check:{os.getpid()}"
    with tempfile.TemporaryDirectory(prefix="paylink-rollback-") as directory:
        temporary = Path(directory)
        dockerfile = temporary / "Dockerfile"
        override = temporary / "compose.override.yml"
        dockerfile.write_text(
            f"FROM {original_image}\n"
            'HEALTHCHECK --interval=1s --timeout=1s --start-period=0s --retries=2 CMD exit 1\n'
            'ENTRYPOINT ["sh", "-c", "sleep 3600"]\n',
            encoding="utf-8",
        )
        override.write_text(
            "services:\n"
            "  app:\n"
            f"    image: {candidate_image}\n"
            "    build: null\n"
            "    healthcheck:\n"
            '      test: ["CMD-SHELL", "exit 1"]\n'
            "      interval: 1s\n"
            "      timeout: 1s\n"
            "      retries: 2\n"
            "      start_period: 0s\n",
            encoding="utf-8",
        )

        failure_seen = False
        try:
            run(["docker", "build", "-t", candidate_image, "-f", str(dockerfile), str(temporary)])
            compose_up([override], os.environ.copy())
            failure_seen = wait_for_health("unhealthy", 45)
        finally:
            restore_env = os.environ.copy()
            restore_env["PAYLINK_APP_IMAGE"] = original_image
            compose_up([], restore_env)
            if not wait_for_health("healthy", 90):
                raise RuntimeError("Rollback did not restore a healthy application container")
            restored_image = run(
                ["docker", "inspect", "--format={{.Config.Image}}", CONTAINER]
            ).stdout.strip()
            if restored_image != original_image:
                raise RuntimeError(f"Rollback restored {restored_image!r}, expected {original_image!r}")
            run(["docker", "image", "rm", candidate_image], check=False)

    if not failure_seen:
        raise RuntimeError("Compose did not report the deliberately unhealthy candidate image")
    print(f"Rollback rehearsal passed. Restored {original_image} and confirmed app health.")


if __name__ == "__main__":
    main()
