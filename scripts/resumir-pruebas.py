"""Imprime el resultado de una tarea de pruebas de Gradle a partir de sus XML."""

import argparse
from pathlib import Path
from xml.etree import ElementTree


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("modulo")
    parser.add_argument("resultados", type=Path)
    args = parser.parse_args()

    suites = [ElementTree.parse(path).getroot() for path in args.resultados.glob("TEST-*.xml")]
    total = sum(int(suite.attrib["tests"]) for suite in suites)
    if total == 0:
        parser.error(f"No hay resultados de pruebas en {args.resultados}")

    fallos = sum(int(suite.get("failures", "0")) for suite in suites)
    errores = sum(int(suite.get("errors", "0")) for suite in suites)
    omitidas = sum(int(suite.get("skipped", "0")) for suite in suites)
    aprobadas = total - fallos - errores - omitidas
    print(f"**{args.modulo}** · {aprobadas}/{total} aprobadas, "
          f"{fallos} fallidas, {errores} con errores y {omitidas} omitidas.")


if __name__ == "__main__":
    main()
