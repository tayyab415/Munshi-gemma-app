#!/bin/bash

# Whisper Model Download Script for Android
# This script helps download and prepare Whisper TensorFlow Lite models

echo "🎤 Whisper Android Model Setup Script"
echo "====================================="

# Set paths
ASSETS_DIR="./app/src/main/assets"
MODELS_DIR="$ASSETS_DIR"
TEMP_DIR="./whisper_models_temp"

# Create directories
mkdir -p "$MODELS_DIR"
mkdir -p "$TEMP_DIR"

echo "📁 Created directories:"
echo "   Assets: $ASSETS_DIR"
echo "   Temp: $TEMP_DIR"
echo

# Function to download a model
download_model() {
    local model_name=$1
    local model_url=$2
    local model_file=$3
    
    echo "⬇️  Downloading $model_name..."
    
    if [ -f "$MODELS_DIR/$model_file" ]; then
        echo "✅ $model_file already exists, skipping download"
        return
    fi
    
    curl -L -o "$TEMP_DIR/$model_file" "$model_url"
    
    if [ $? -eq 0 ]; then
        mv "$TEMP_DIR/$model_file" "$MODELS_DIR/$model_file"
        echo "✅ Successfully downloaded $model_name"
        echo "   Size: $(du -h "$MODELS_DIR/$model_file" | cut -f1)"
    else
        echo "❌ Failed to download $model_name"
    fi
    echo
}

echo "🤖 Available Whisper Models:"
echo "1. Tiny (39MB) - Fast, basic accuracy"
echo "2. Base (74MB) - Balanced speed and accuracy"
echo "3. Small (244MB) - Better accuracy, slower"
echo "4. Download from GitHub repositories"
echo

# Model selection
read -p "Choose model to download (1-4): " choice

case $choice in
    1)
        echo "📦 Downloading Whisper Tiny model..."
        # You would need to replace these URLs with actual model download links
        echo "⚠️  Note: You need to manually download models from:"
        echo "   - https://github.com/nyadla-sys/whisper.tflite"
        echo "   - https://github.com/vilassn/whisper_android"
        echo
        echo "📝 Manual steps:"
        echo "1. Go to one of the GitHub repositories above"
        echo "2. Download whisper-tiny.tflite"
        echo "3. Copy it to: $MODELS_DIR/"
        ;;
    2)
        echo "📦 Downloading Whisper Base model..."
        echo "⚠️  Same manual process as Tiny model"
        ;;
    3)
        echo "📦 Downloading Whisper Small model..."
        echo "⚠️  Same manual process as Tiny model"
        ;;
    4)
        echo "🔗 GitHub Repositories for Manual Download:"
        echo
        echo "📍 nyadla-sys/whisper.tflite:"
        echo "   https://github.com/nyadla-sys/whisper.tflite"
        echo "   - Enhanced quantized models"
        echo "   - Optimized for mobile devices"
        echo
        echo "📍 vilassn/whisper_android:"
        echo "   https://github.com/vilassn/whisper_android"
        echo "   - Complete Android implementation"
        echo "   - Includes conversion scripts"
        echo
        echo "📍 Model files to look for:"
        echo "   - whisper-tiny.tflite (recommended)"
        echo "   - vocab.bin (optional but helpful)"
        ;;
    *)
        echo "❌ Invalid choice"
        ;;
esac

echo
echo "📋 Setup Instructions:"
echo "1. Download model files from the GitHub repositories"
echo "2. Copy them to: $MODELS_DIR/"
echo "3. Ensure files are named correctly:"
echo "   - whisper-tiny.tflite (main model)"
echo "   - vocab.bin (vocabulary, optional)"
echo "4. Clean and rebuild your Android project"
echo "5. Test the app - it should automatically detect the models"
echo

echo "🔍 Current models in assets folder:"
if [ -d "$MODELS_DIR" ]; then
    ls -la "$MODELS_DIR"/*.tflite 2>/dev/null || echo "   No .tflite files found"
    ls -la "$MODELS_DIR"/*.bin 2>/dev/null || echo "   No .bin files found"
else
    echo "   Assets folder doesn't exist yet"
fi

echo
echo "🧪 Testing Model Integration:"
echo "The WhisperTensorFlowLite class will:"
echo "✅ Automatically detect model files"
echo "✅ Fall back to intelligent simulation if models not found"
echo "✅ Process audio and extract quantity-item pairs"
echo "✅ Support food ordering patterns like '2 samosa', '3 burger'"

echo
echo "📖 For more information, see:"
echo "   - README_WHISPER_MODELS.md in the assets folder"
echo "   - https://farmaker47.medium.com/whisper-tflite-model-inside-an-android-application-3165976d753d"

# Cleanup
rm -rf "$TEMP_DIR"
echo
echo "🎉 Setup script completed!"
