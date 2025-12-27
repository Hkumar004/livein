#!/bin/bash

# Deployment script for Chef Feature Cloud Functions
# This script deploys Firebase Cloud Functions for chef notifications

echo "🚀 Deploying Firebase Cloud Functions for Chef Feature..."
echo ""

# Check if Firebase CLI is installed
if ! command -v firebase &> /dev/null; then
    echo "❌ Firebase CLI not found. Please install it first:"
    echo "   npm install -g firebase-tools"
    exit 1
fi

# Check if logged in
echo "📋 Checking Firebase login status..."
if ! firebase projects:list &> /dev/null; then
    echo "❌ Not logged in to Firebase. Please run:"
    echo "   firebase login"
    exit 1
fi

# Navigate to functions directory
SCRIPT_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
cd "$SCRIPT_DIR"

echo "📦 Installing dependencies..."
npm install

if [ $? -ne 0 ]; then
    echo "❌ Failed to install dependencies"
    exit 1
fi

echo ""
echo "🚀 Deploying Cloud Functions..."
echo ""

# Deploy functions
firebase deploy --only functions

if [ $? -eq 0 ]; then
    echo ""
    echo "✅ Deployment successful!"
    echo ""
    echo "📋 Next steps:"
    echo "   1. Create Firestore indexes (see FIREBASE_SETUP_GUIDE.md)"
    echo "   2. Test notifications by creating a chef request"
    echo "   3. Check function logs: firebase functions:log"
else
    echo ""
    echo "❌ Deployment failed. Please check the error messages above."
    exit 1
fi

