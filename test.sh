#!/bin/bash
javac -cp rars-vect.jar test/Test.java
java -cp test:rars-vect.jar Test
rm test/Test.class
