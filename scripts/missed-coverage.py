#!/usr/bin/env python3
"""Lists every line JaCoCo reports as not fully covered. Run after ./mvnw verify."""
import pathlib
import sys
import xml.etree.ElementTree as ET

root = pathlib.Path(__file__).resolve().parent.parent
missed = 0
for report in sorted(root.glob("*/target/site/jacoco/jacoco.xml")):
    for package in ET.parse(report).getroot().iter("package"):
        for source in package.iter("sourcefile"):
            for line in source.iter("line"):
                if line.get("mi") != "0" or line.get("mb") != "0":
                    missed += 1
                    print(f"{package.get('name')}/{source.get('name')}:{line.get('nr')} "
                          f"instructions={line.get('mi')} branches={line.get('mb')}")
print(f"{missed} lines not fully covered")
sys.exit(1 if missed else 0)
