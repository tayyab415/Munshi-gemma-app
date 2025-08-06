# Munshi Installation Guide 📱

## Quick Installation (Recommended)

### Step 1: Download the APK
- Download `munshi-business-analyst-v1.0.0.apk` from the releases folder
- File size: 243 MB (ensure sufficient storage space)

### Step 2: Enable Unknown Sources
1. Open **Settings** on your Android device
2. Go to **Security** or **Privacy** (varies by device)
3. Find **Install unknown apps** or **Unknown sources**
4. Enable installation from your file manager or browser

### Step 3: Install Munshi
1. Locate the downloaded APK file in your Downloads folder
2. Tap on the APK file to start installation
3. Tap **Install** when prompted
4. Wait for installation to complete (may take 1-2 minutes)

### Step 4: Initial Setup
1. Open **Munshi** from your app drawer
2. Grant **Microphone** permission when requested
3. Select your preferred language (Hindi/Marathi/English)
4. Wait for AI models to initialize (first time only: 30-60 seconds)
5. Complete the voice calibration tutorial

## Detailed Installation Instructions

### For Street Vendors (Step-by-Step)

#### **Before You Start**
- Ensure your phone has Android 7.0 or newer
- Have at least 500 MB free storage space
- Connect to WiFi for faster download (optional but recommended)

#### **Installation Process**

**Step 1: Get the App File**
```
1. Go to: [GitHub Releases Page]
2. Look for "munshi-business-analyst-v1.0.0.apk"
3. Tap the download link
4. Wait for download to complete
```

**Step 2: Prepare Your Phone**
```
1. Open "Settings" app
2. Scroll down to "Security" or "Privacy"
3. Find "Install unknown apps" or "Unknown sources"
4. Find your browser or file manager in the list
5. Turn ON "Allow from this source"
```

**Step 3: Install the App**
```
1. Open your "Downloads" folder
2. Find "munshi-business-analyst-v1.0.0.apk"
3. Tap on it
4. Tap "Install" button
5. Wait patiently for installation
```

**Step 4: First Time Setup**
```
1. Find "Munshi" app icon on your home screen
2. Tap to open
3. Allow microphone access (tap "Allow")
4. Choose your language:
   - हिंदी (Hindi)
   - मराठी (Marathi) 
   - English
5. Wait for setup to complete
```

**Step 5: Test Your Voice**
```
1. Tap the big microphone button
2. Say "दो समोसा" or "2 samosa"
3. Check if it recognizes correctly
4. You're ready to use Munshi!
```

### For Developers

#### **From Source Code**
```bash
# Clone the repository
git clone https://github.com/tayyab415/munshi.git
cd munshi/Android/src

# Set up local.properties
echo "sdk.dir=$ANDROID_HOME" > local.properties

# Build debug APK
./gradlew assembleDebug

# Or build release APK
./gradlew assembleRelease

# Install on connected device
./gradlew installDebug
```

#### **Development Setup**
```bash
# Required tools
- Android Studio Arctic Fox or newer
- Android SDK 24+ (Android 7.0+)
- Kotlin 1.9.0+
- Gradle 8.0+

# Environment variables
export ANDROID_HOME=/path/to/android-sdk
export PATH=$PATH:$ANDROID_HOME/tools:$ANDROID_HOME/platform-tools
```

## Troubleshooting

### Common Installation Issues

#### **"App not installed" Error**
**Cause:** Insufficient storage space or corrupted download
**Solution:**
1. Free up at least 500 MB storage space
2. Re-download the APK file
3. Try installing again

#### **"Install blocked" Message**
**Cause:** Unknown sources not enabled
**Solution:**
1. Go to Settings > Security
2. Enable "Unknown sources" or "Install unknown apps"
3. Allow installation from your file manager

#### **"Parse error" or "Invalid APK"**
**Cause:** Incomplete or corrupted download
**Solution:**
1. Delete the APK file
2. Re-download from official source
3. Ensure download completed fully

#### **App crashes on startup**
**Cause:** Incompatible device or insufficient RAM
**Solution:**
1. Check if device has Android 7.0+ 
2. Free up RAM by closing other apps
3. Restart device and try again

### Performance Issues

#### **Slow voice recognition**
**Possible Causes & Solutions:**
- **Background apps**: Close unnecessary apps
- **Low RAM**: Restart device before using
- **Background noise**: Use in quieter environment
- **Microphone**: Clean microphone area

#### **App takes long to start**
**Normal Behavior:**
- First launch: 30-60 seconds (model loading)
- Subsequent launches: 5-10 seconds
- This is normal due to AI model initialization

#### **Large app size (243 MB)**
**Explanation:**
- Contains full AI models for offline use
- Ensures privacy and works without internet
- Worth the space for complete functionality

### Device Compatibility

#### **Minimum Requirements**
- **Android Version**: 7.0 (API 24) or higher
- **RAM**: 512 MB minimum, 1 GB recommended
- **Storage**: 500 MB free space
- **Processor**: ARMv7 or ARM64
- **Hardware**: Working microphone

#### **Recommended Specifications**
- **Android Version**: 9.0 or higher
- **RAM**: 2 GB or more
- **Storage**: 1 GB free space
- **Processor**: ARM64 (64-bit)
- **Hardware**: Noise-canceling microphone

#### **Tested Devices**
✅ **Fully Compatible:**
- Samsung Galaxy series (S8+, Note 9+)
- Google Pixel series (Pixel 3+)
- OnePlus 6+
- Xiaomi Redmi 6+
- Motorola Moto G6+

⚠️ **May Have Issues:**
- Very old devices (2017 or earlier)
- Devices with <1GB RAM
- Modified/rooted Android systems

## Security & Privacy

### **Data Protection**
- ✅ All processing happens on your device
- ✅ No internet connection required after setup
- ✅ No data sent to external servers
- ✅ Voice recordings not stored permanently
- ✅ Business data encrypted locally

### **Permissions Explained**
- **🎤 Microphone**: Required for voice order input
- **💾 Storage**: Optional, for backup functionality
- **🔒 Wake Lock**: Prevents sleep during processing

### **What Data is Collected**
- ❌ No personal information
- ❌ No voice recordings stored
- ❌ No location tracking
- ✅ Only local order history (on your device)
- ✅ Basic app usage statistics (offline)

## Getting Help

### **Self-Help Resources**
1. **App Tutorial**: Built-in guided tour on first launch
2. **Voice Examples**: Practice with sample commands
3. **FAQ Section**: Common questions answered in-app
4. **Help Videos**: YouTube channel with tutorials

### **Community Support**
- **WhatsApp Groups**: Regional language support groups
- **Facebook Groups**: Street vendor community discussions
- **Local Training**: Community workshops in major cities

### **Technical Support**
- **Email**: support@munshi-app.com
- **GitHub Issues**: Report bugs and request features
- **Phone**: +91-XXX-XXX-XXXX (business hours)

### **Professional Training**
Available in major cities:
- Mumbai: Weekend workshops for street vendors
- Delhi: Evening training sessions
- Bangalore: Tech support meetups
- Hyderabad: Community demonstrations

---

## Quick Start Checklist ✅

- [ ] Downloaded APK file (243 MB)
- [ ] Enabled "Unknown sources" in phone settings
- [ ] Installed Munshi app successfully
- [ ] Granted microphone permission
- [ ] Selected preferred language
- [ ] Completed voice calibration
- [ ] Tested first voice order
- [ ] Ready to use for business!

**Need help?** Contact us at support@munshi-app.com or join our community forums.

**Happy selling with Munshi!** 🎉
