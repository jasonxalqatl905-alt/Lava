#!/bin/bash

# Optimized build script for LavaBurgerSystem
echo "🚀 Building optimized LavaBurgerSystem..."

# Clean previous builds
echo "🧹 Cleaning previous builds..."
rm -rf out/artifacts/optimized-java.jar
rm -rf out/production/optimized/

# Create optimized directory
mkdir -p out/production/optimized
mkdir -p out/artifacts

# Use existing compiled classes and create optimized JAR
echo "📦 Creating optimized JAR from existing classes..."

# Copy existing compiled classes
cp -r out/production/java/* out/production/optimized/

# Create optimized JAR without SQLite driver (external dependency)
jar cfe out/artifacts/optimized-java.jar LavaBurgerSystem \
    -C out/production/optimized .

# Get file sizes
ORIGINAL_SIZE=$(du -h out/artifacts/java.jar | cut -f1)
OPTIMIZED_SIZE=$(du -h out/artifacts/optimized-java.jar | cut -f1)
SQLITE_SIZE=$(du -h "sqlite-jdbc-3.50.2.0 (1).jar" | cut -f1)

echo "📊 Size comparison:"
echo "   Original JAR (with SQLite): $ORIGINAL_SIZE"
echo "   Optimized JAR (without SQLite): $OPTIMIZED_SIZE"
echo "   SQLite driver (external): $SQLITE_SIZE"

# Calculate size reduction
ORIGINAL_BYTES=$(du -b out/artifacts/java.jar | cut -f1)
OPTIMIZED_BYTES=$(du -b out/artifacts/optimized-java.jar | cut -f1)
REDUCTION=$((ORIGINAL_BYTES - OPTIMIZED_BYTES))
REDUCTION_PERCENT=$((REDUCTION * 100 / ORIGINAL_BYTES))

echo "   Size reduction: $REDUCTION_PERCENT% ($((REDUCTION / 1024 / 1024))MB saved)"

echo "✅ Build completed successfully!"
echo "💡 To run: java -cp 'optimized-java.jar:sqlite-jdbc-3.50.2.0 (1).jar' LavaBurgerSystem"