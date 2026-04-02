#!/bin/bash

# Run script for optimized LavaBurgerSystem
echo "🚀 Starting optimized LavaBurgerSystem..."

# Check if optimized JAR exists
if [ ! -f "out/artifacts/optimized-java.jar" ]; then
    echo "❌ Optimized JAR not found. Building first..."
    ./build-optimized.sh
fi

# Check if SQLite driver exists
if [ ! -f "sqlite-jdbc-3.50.2.0 (1).jar" ]; then
    echo "❌ SQLite JDBC driver not found!"
    echo "Please ensure 'sqlite-jdbc-3.50.2.0 (1).jar' is in the current directory"
    exit 1
fi

# Run the optimized application
echo "✅ Starting application with optimizations..."
echo "📊 Bundle size: $(du -h out/artifacts/optimized-java.jar | cut -f1)"
echo "📊 SQLite driver: $(du -h "sqlite-jdbc-3.50.2.0 (1).jar" | cut -f1)"
echo ""

java -cp "out/artifacts/optimized-java.jar:sqlite-jdbc-3.50.2.0 (1).jar" LavaBurgerSystem