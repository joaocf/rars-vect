#!/bin/bash
set -e
cd "$(dirname "$0")/.."
# Dedicated scripting language test suite.
# Run this script when the grammar or semantics of the scripting language change.
javac -cp rars-vect.jar test/ScriptingTest.java
trap 'rm -f test/ScriptingTest.class' EXIT
java -cp rars-vect.jar:test ScriptingTest
