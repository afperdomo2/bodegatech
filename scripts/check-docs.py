#!/usr/bin/env python3
"""Valida la estructura y los enlaces de la documentación.

Comprueba:
- que los enlaces relativos de los Markdown resuelven a un archivo o directorio;
- que todos los documentos del mapa están enlazados desde docs/README.md;
- que no hay números de ADR duplicados;
- que no quedan referencias a rutas antiguas de documentos movidos.
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DOCS = ROOT / "docs"
INDEX = DOCS / "README.md"

EXCLUDED_DIRS = {".git", "node_modules", ".agents", ".venv", "build", "dist"}
LINK_RE = re.compile(r"\]\(([^)]+)\)")
ASSET_RE = re.compile(r'(?:src|srcset)="([^"]+)"')
ADR_RE = re.compile(r"^(\d{4})-.+\.md$")

REQUIRED_INDEX_LINKS = {
    "architecture.md",
    "backend/README.md",
    "backend/database.md",
    "backend/api-conventions.md",
    "backend/testing.md",
    "frontend/README.md",
    "frontend/testing.md",
    "operations/configuration.md",
    "operations/deployment.md",
    "adr/README.md",
}

OLD_PATHS = (
    "docs/backend.md",
    "docs/testing.md",
    "docs/database.md",
    "docs/api-conventions.md",
    "docs/frontend.md",
    "docs/frontend-testing.md",
    "docs/configuration.md",
    "docs/deployment.md",
    "0015-datos-semilla-solo-en-desarrollo.md",
)


def iter_markdown() -> list[Path]:
    return [
        path
        for path in sorted(ROOT.rglob("*.md"))
        if not any(part in EXCLUDED_DIRS for part in path.parts)
    ]


def iter_text_files() -> list[Path]:
    suffixes = {".md", ".java", ".ts", ".html", ".yml", ".yaml", ".sh", ".txt", ".example"}
    files = []
    for path in sorted(ROOT.rglob("*")):
        if not path.is_file() or any(part in EXCLUDED_DIRS for part in path.parts):
            continue
        if path.suffix in suffixes or path.name in {"Makefile", "Dockerfile"}:
            files.append(path)
    return files


def resolve_link(source: Path, target: str) -> Path | None:
    if target.startswith(("http://", "https://", "mailto:", "#", "/")):
        return None
    path_part = target.split("#", 1)[0].split("?", 1)[0]
    if not path_part or path_part.startswith("<") or "{" in path_part:
        return None
    resolved = (source.parent / path_part).resolve()
    try:
        resolved.relative_to(ROOT)
    except ValueError:
        return None
    return resolved


def check_links(errors: list[str]) -> None:
    for markdown in iter_markdown():
        in_fence = False
        for lineno, line in enumerate(markdown.read_text(encoding="utf-8").splitlines(), 1):
            if line.lstrip().startswith("```"):
                in_fence = not in_fence
                continue
            if in_fence:
                continue
            for match in LINK_RE.finditer(line):
                target = match.group(1)
                resolved = resolve_link(markdown, target)
                if resolved is None:
                    continue
                if not resolved.exists():
                    rel = markdown.relative_to(ROOT).as_posix()
                    errors.append(f"{rel}:{lineno}: enlace roto: {target}")


def check_assets(errors: list[str]) -> None:
    for markdown in iter_markdown():
        in_fence = False
        for lineno, line in enumerate(markdown.read_text(encoding="utf-8").splitlines(), 1):
            if line.lstrip().startswith("```"):
                in_fence = not in_fence
                continue
            if in_fence:
                continue
            for match in ASSET_RE.finditer(line):
                candidates = match.group(1).split(",")
                for candidate in candidates:
                    target = candidate.strip().split()[0]
                    resolved = resolve_link(markdown, target)
                    if resolved is None:
                        continue
                    if not resolved.exists():
                        rel = markdown.relative_to(ROOT).as_posix()
                        errors.append(f"{rel}:{lineno}: asset roto: {target}")


def check_index(errors: list[str]) -> None:
    if not INDEX.is_file():
        errors.append("docs/README.md no existe")
        return

    linked: set[str] = set()
    for match in LINK_RE.finditer(INDEX.read_text(encoding="utf-8")):
        resolved = resolve_link(INDEX, match.group(1))
        if resolved is None:
            continue
        try:
            linked.add(resolved.relative_to(DOCS).as_posix())
        except ValueError:
            continue

    for required in sorted(REQUIRED_INDEX_LINKS):
        if required not in linked:
            errors.append(f"docs/README.md: falta el enlace a docs/{required}")


def check_adr_numbers(errors: list[str]) -> None:
    seen: dict[str, Path] = {}
    for adr in sorted((DOCS / "adr").glob("*.md")):
        match = ADR_RE.match(adr.name)
        if not match:
            continue
        number = match.group(1)
        if number in seen:
            errors.append(
                f"ADR duplicado {number}: {seen[number].name} y {adr.name}"
            )
        else:
            seen[number] = adr


def check_old_paths(errors: list[str]) -> None:
    checker = Path(__file__).resolve()
    for path in iter_text_files():
        if path.resolve() == checker:
            continue
        try:
            text = path.read_text(encoding="utf-8")
        except UnicodeDecodeError:
            continue
        for old in OLD_PATHS:
            if old in text:
                rel = path.relative_to(ROOT).as_posix()
                errors.append(f"{rel}: referencia a ruta antigua: {old}")


def main() -> int:
    errors: list[str] = []
    check_links(errors)
    check_assets(errors)
    check_index(errors)
    check_adr_numbers(errors)
    check_old_paths(errors)

    if errors:
        for error in errors:
            print(f"ERROR: {error}", file=sys.stderr)
        return 1

    print("OK: documentación y enlaces coherentes")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
