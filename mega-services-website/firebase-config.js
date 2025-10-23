// Firebase Configuration for Mega Services Website
// This file contains the Firebase setup and initialization

// Firebase configuration object
// Replace these values with your actual Firebase project configuration
const firebaseConfig = {
    apiKey: "your-api-key-here",
    authDomain: "your-project-id.firebaseapp.com",
    projectId: "your-project-id",
    storageBucket: "your-project-id.appspot.com",
    messagingSenderId: "your-sender-id",
    appId: "your-app-id",
    measurementId: "your-measurement-id"
};

// Initialize Firebase
let firebase;
let db;

// Check if Firebase is available and initialize
try {
    if (typeof firebase !== 'undefined' && firebase.apps.length === 0) {
        // Initialize Firebase
        firebase.initializeApp(firebaseConfig);
        db = firebase.firestore();
        
        // Enable offline persistence
        db.enablePersistence()
            .catch((err) => {
                if (err.code === 'failed-precondition') {
                    console.warn('Firebase persistence failed: Multiple tabs open');
                } else if (err.code === 'unimplemented') {
                    console.warn('Firebase persistence not available in this browser');
                }
            });
        
        console.log('Firebase initialized successfully');
    } else if (typeof firebase !== 'undefined') {
        // Firebase already initialized
        db = firebase.firestore();
        console.log('Firebase already initialized');
    } else {
        console.warn('Firebase not loaded. Please check your Firebase CDN links.');
    }
} catch (error) {
    console.error('Firebase initialization error:', error);
}

// Firebase utility functions
const FirebaseUtils = {
    // Submit data to a Firestore collection
    async submitData(collection, data) {
        try {
            if (!db) {
                throw new Error('Firebase not initialized');
            }
            
            const docRef = await db.collection(collection).add({
                ...data,
                createdAt: firebase.firestore.FieldValue.serverTimestamp(),
                updatedAt: firebase.firestore.FieldValue.serverTimestamp()
            });
            
            console.log(`Document written with ID: ${docRef.id}`);
            return docRef.id;
        } catch (error) {
            console.error('Error adding document:', error);
            throw error;
        }
    },

    // Get data from a Firestore collection
    async getData(collection, limit = 10) {
        try {
            if (!db) {
                throw new Error('Firebase not initialized');
            }
            
            const snapshot = await db.collection(collection)
                .orderBy('createdAt', 'desc')
                .limit(limit)
                .get();
            
            const data = [];
            snapshot.forEach(doc => {
                data.push({
                    id: doc.id,
                    ...doc.data()
                });
            });
            
            return data;
        } catch (error) {
            console.error('Error getting documents:', error);
            throw error;
        }
    },

    // Update a document in Firestore
    async updateData(collection, docId, data) {
        try {
            if (!db) {
                throw new Error('Firebase not initialized');
            }
            
            await db.collection(collection).doc(docId).update({
                ...data,
                updatedAt: firebase.firestore.FieldValue.serverTimestamp()
            });
            
            console.log(`Document ${docId} updated successfully`);
        } catch (error) {
            console.error('Error updating document:', error);
            throw error;
        }
    },

    // Delete a document from Firestore
    async deleteData(collection, docId) {
        try {
            if (!db) {
                throw new Error('Firebase not initialized');
            }
            
            await db.collection(collection).doc(docId).delete();
            console.log(`Document ${docId} deleted successfully`);
        } catch (error) {
            console.error('Error deleting document:', error);
            throw error;
        }
    },

    // Listen to real-time updates
    listenToCollection(collection, callback, limit = 10) {
        try {
            if (!db) {
                throw new Error('Firebase not initialized');
            }
            
            return db.collection(collection)
                .orderBy('createdAt', 'desc')
                .limit(limit)
                .onSnapshot(callback);
        } catch (error) {
            console.error('Error setting up listener:', error);
            throw error;
        }
    }
};

// Form submission handlers using Firebase
const FormHandlers = {
    // Handle booking form submission
    async handleBooking(data) {
        try {
            const bookingData = {
                ...data,
                status: 'pending',
                type: 'booking'
            };
            
            const docId = await FirebaseUtils.submitData('bookings', bookingData);
            
            // Send email notification (optional)
            await this.sendEmailNotification('booking', bookingData);
            
            return docId;
        } catch (error) {
            console.error('Booking submission error:', error);
            throw error;
        }
    },

    // Handle contact form submission
    async handleContact(data) {
        try {
            const contactData = {
                ...data,
                status: 'new',
                type: 'contact'
            };
            
            const docId = await FirebaseUtils.submitData('contacts', contactData);
            
            // Send email notification (optional)
            await this.sendEmailNotification('contact', contactData);
            
            return docId;
        } catch (error) {
            console.error('Contact submission error:', error);
            throw error;
        }
    },

    // Handle newsletter subscription
    async handleNewsletter(data) {
        try {
            // Check if email already exists
            const existingSubscriptions = await FirebaseUtils.getData('newsletters', 100);
            const emailExists = existingSubscriptions.some(sub => sub.email === data.email);
            
            if (emailExists) {
                throw new Error('Email already subscribed');
            }
            
            const newsletterData = {
                ...data,
                status: 'active',
                type: 'newsletter'
            };
            
            const docId = await FirebaseUtils.submitData('newsletters', newsletterData);
            
            return docId;
        } catch (error) {
            console.error('Newsletter subscription error:', error);
            throw error;
        }
    },

    // Send email notification (placeholder for email service integration)
    async sendEmailNotification(type, data) {
        // This is a placeholder for email service integration
        // You can integrate with services like SendGrid, EmailJS, or your own backend
        console.log(`Email notification for ${type}:`, data);
        
        // Example integration with EmailJS or similar service
        // await emailService.send({
        //     to: 'admin@megaservices-egypt.com',
        //     subject: `New ${type} submission`,
        //     template: type,
        //     data: data
        // });
    }
};

// Analytics and tracking (optional)
const Analytics = {
    // Track form submissions
    trackFormSubmission(formType, success = true) {
        if (typeof gtag !== 'undefined') {
            gtag('event', 'form_submit', {
                'form_type': formType,
                'success': success
            });
        }
    },

    // Track page views
    trackPageView(pageName) {
        if (typeof gtag !== 'undefined') {
            gtag('event', 'page_view', {
                'page_name': pageName
            });
        }
    },

    // Track user interactions
    trackInteraction(action, category, label) {
        if (typeof gtag !== 'undefined') {
            gtag('event', action, {
                'event_category': category,
                'event_label': label
            });
        }
    }
};

// Error handling and logging
const ErrorHandler = {
    logError(error, context = '') {
        console.error(`Error in ${context}:`, error);
        
        // Send error to Firebase (optional)
        if (db) {
            db.collection('errors').add({
                error: error.message,
                stack: error.stack,
                context: context,
                timestamp: firebase.firestore.FieldValue.serverTimestamp(),
                userAgent: navigator.userAgent,
                url: window.location.href
            }).catch(err => {
                console.error('Failed to log error to Firebase:', err);
            });
        }
    },

    handleFirebaseError(error) {
        let userMessage = 'An unexpected error occurred. Please try again.';
        
        switch (error.code) {
            case 'permission-denied':
                userMessage = 'You do not have permission to perform this action.';
                break;
            case 'unavailable':
                userMessage = 'Service is temporarily unavailable. Please try again later.';
                break;
            case 'unauthenticated':
                userMessage = 'Please refresh the page and try again.';
                break;
            case 'already-exists':
                userMessage = 'This item already exists.';
                break;
            case 'not-found':
                userMessage = 'The requested item was not found.';
                break;
            default:
                userMessage = error.message || userMessage;
        }
        
        return userMessage;
    }
};

// Export for use in main.js
window.FirebaseUtils = FirebaseUtils;
window.FormHandlers = FormHandlers;
window.Analytics = Analytics;
window.ErrorHandler = ErrorHandler;

// Initialize Firebase when DOM is loaded
document.addEventListener('DOMContentLoaded', function() {
    console.log('Firebase configuration loaded');
    
    // Test Firebase connection
    if (db) {
        console.log('Firebase connection established');
    } else {
        console.warn('Firebase connection failed. Forms will not work properly.');
    }
});