// Main JavaScript file for Mega Services website
// Handles navigation, forms, animations, and Firebase integration

// DOM Content Loaded
document.addEventListener('DOMContentLoaded', function() {
    initializeApp();
});

// Initialize all app functionality
function initializeApp() {
    initializeNavigation();
    initializeAnimations();
    initializeForms();
    initializeFAQ();
    initializeScrollEffects();
    initializeLazyLoading();
}

// Navigation functionality
function initializeNavigation() {
    const navbar = document.getElementById('navbar');
    const hamburger = document.getElementById('hamburger');
    const navMenu = document.getElementById('nav-menu');
    const navLinks = document.querySelectorAll('.nav-link');

    // Mobile menu toggle
    hamburger.addEventListener('click', function() {
        hamburger.classList.toggle('active');
        navMenu.classList.toggle('active');
        document.body.classList.toggle('menu-open');
    });

    // Close mobile menu when clicking on links
    navLinks.forEach(link => {
        link.addEventListener('click', function() {
            hamburger.classList.remove('active');
            navMenu.classList.remove('active');
            document.body.classList.remove('menu-open');
        });
    });

    // Close mobile menu when clicking outside
    document.addEventListener('click', function(e) {
        if (!hamburger.contains(e.target) && !navMenu.contains(e.target)) {
            hamburger.classList.remove('active');
            navMenu.classList.remove('active');
            document.body.classList.remove('menu-open');
        }
    });

    // Navbar scroll effect
    window.addEventListener('scroll', function() {
        if (window.scrollY > 50) {
            navbar.classList.add('scrolled');
        } else {
            navbar.classList.remove('scrolled');
        }
    });

    // Smooth scrolling for navigation links
    navLinks.forEach(link => {
        link.addEventListener('click', function(e) {
            e.preventDefault();
            const targetId = this.getAttribute('href');
            const targetSection = document.querySelector(targetId);
            
            if (targetSection) {
                const offsetTop = targetSection.offsetTop - 70; // Account for fixed navbar
                window.scrollTo({
                    top: offsetTop,
                    behavior: 'smooth'
                });
            }
        });
    });
}

// Initialize AOS animations
function initializeAnimations() {
    if (typeof AOS !== 'undefined') {
        AOS.init({
            duration: 800,
            easing: 'ease-in-out',
            once: true,
            offset: 100
        });
    }
}

// Form handling
function initializeForms() {
    // Booking form
    const bookingForm = document.getElementById('booking-form');
    if (bookingForm) {
        bookingForm.addEventListener('submit', handleBookingSubmit);
    }

    // Contact form
    const contactForm = document.getElementById('contact-form');
    if (contactForm) {
        contactForm.addEventListener('submit', handleContactSubmit);
    }

    // Newsletter form
    const newsletterForm = document.getElementById('newsletter-form');
    if (newsletterForm) {
        newsletterForm.addEventListener('submit', handleNewsletterSubmit);
    }

    // Real-time form validation
    initializeFormValidation();
}

// Form validation
function initializeFormValidation() {
    const forms = document.querySelectorAll('form');
    
    forms.forEach(form => {
        const inputs = form.querySelectorAll('input, textarea, select');
        
        inputs.forEach(input => {
            // Real-time validation
            input.addEventListener('blur', function() {
                validateField(this);
            });
            
            input.addEventListener('input', function() {
                clearFieldError(this);
            });
        });
    });
}

// Validate individual field
function validateField(field) {
    const value = field.value.trim();
    const fieldName = field.name;
    const errorElement = document.getElementById(field.id + '-error');
    
    let isValid = true;
    let errorMessage = '';

    // Required field validation
    if (field.hasAttribute('required') && !value) {
        isValid = false;
        errorMessage = 'This field is required';
    }
    
    // Email validation
    if (fieldName === 'email' && value) {
        const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
        if (!emailRegex.test(value)) {
            isValid = false;
            errorMessage = 'Please enter a valid email address';
        }
    }
    
    // Phone validation
    if (fieldName === 'phone' && value) {
        const phoneRegex = /^[\+]?[1-9][\d]{0,15}$/;
        if (!phoneRegex.test(value.replace(/\s/g, ''))) {
            isValid = false;
            errorMessage = 'Please enter a valid phone number';
        }
    }

    // Show/hide error
    if (isValid) {
        clearFieldError(field);
    } else {
        showFieldError(field, errorMessage);
    }
    
    return isValid;
}

// Show field error
function showFieldError(field, message) {
    const errorElement = document.getElementById(field.id + '-error');
    if (errorElement) {
        errorElement.textContent = message;
        errorElement.classList.add('show');
    }
    field.classList.add('error');
}

// Clear field error
function clearFieldError(field) {
    const errorElement = document.getElementById(field.id + '-error');
    if (errorElement) {
        errorElement.textContent = '';
        errorElement.classList.remove('show');
    }
    field.classList.remove('error');
}

// Validate entire form
function validateForm(form) {
    const inputs = form.querySelectorAll('input[required], textarea[required], select[required]');
    let isFormValid = true;
    
    inputs.forEach(input => {
        if (!validateField(input)) {
            isFormValid = false;
        }
    });
    
    return isFormValid;
}

// Handle booking form submission
async function handleBookingSubmit(e) {
    e.preventDefault();
    
    const form = e.target;
    const submitBtn = document.getElementById('booking-submit');
    const successMsg = document.getElementById('booking-success');
    const errorMsg = document.getElementById('booking-error');
    
    // Validate form
    if (!validateForm(form)) {
        return;
    }
    
    // Show loading state
    showLoadingState(submitBtn);
    hideMessages(successMsg, errorMsg);
    
    try {
        // Prepare form data
        const formData = {
            name: form.name.value.trim(),
            email: form.email.value.trim(),
            phone: form.phone.value.trim(),
            dates: form.dates.value.trim(),
            guests: form.guests.value,
            services: form.services.value.trim(),
            message: form.message.value.trim(),
            timestamp: new Date().toISOString(),
            type: 'booking'
        };
        
        // Submit to Firebase using FormHandlers
        if (typeof FormHandlers !== 'undefined') {
            await FormHandlers.handleBooking(formData);
        } else {
            await submitToFirebase('bookings', formData);
        }
        
        // Track analytics
        if (typeof Analytics !== 'undefined') {
            Analytics.trackFormSubmission('booking', true);
        }
        
        // Show success message
        showSuccessMessage(successMsg);
        form.reset();
        
    } catch (error) {
        console.error('Booking submission error:', error);
        if (typeof ErrorHandler !== 'undefined') {
            ErrorHandler.logError(error, 'handleBookingSubmit');
        }
        showErrorMessage(errorMsg);
        
        // Track analytics
        if (typeof Analytics !== 'undefined') {
            Analytics.trackFormSubmission('booking', false);
        }
    } finally {
        hideLoadingState(submitBtn);
    }
}

// Handle contact form submission
async function handleContactSubmit(e) {
    e.preventDefault();
    
    const form = e.target;
    const submitBtn = document.getElementById('contact-submit');
    const successMsg = document.getElementById('contact-success');
    const errorMsg = document.getElementById('contact-error');
    
    // Validate form
    if (!validateForm(form)) {
        return;
    }
    
    // Show loading state
    showLoadingState(submitBtn);
    hideMessages(successMsg, errorMsg);
    
    try {
        // Prepare form data
        const formData = {
            name: form.name.value.trim(),
            email: form.email.value.trim(),
            subject: form.subject.value.trim(),
            message: form.message.value.trim(),
            timestamp: new Date().toISOString(),
            type: 'contact'
        };
        
        // Submit to Firebase using FormHandlers
        if (typeof FormHandlers !== 'undefined') {
            await FormHandlers.handleContact(formData);
        } else {
            await submitToFirebase('contacts', formData);
        }
        
        // Track analytics
        if (typeof Analytics !== 'undefined') {
            Analytics.trackFormSubmission('contact', true);
        }
        
        // Show success message
        showSuccessMessage(successMsg);
        form.reset();
        
    } catch (error) {
        console.error('Contact submission error:', error);
        if (typeof ErrorHandler !== 'undefined') {
            ErrorHandler.logError(error, 'handleContactSubmit');
        }
        showErrorMessage(errorMsg);
        
        // Track analytics
        if (typeof Analytics !== 'undefined') {
            Analytics.trackFormSubmission('contact', false);
        }
    } finally {
        hideLoadingState(submitBtn);
    }
}

// Handle newsletter form submission
async function handleNewsletterSubmit(e) {
    e.preventDefault();
    
    const form = e.target;
    const submitBtn = document.getElementById('newsletter-submit');
    const successMsg = document.getElementById('newsletter-success');
    const errorMsg = document.getElementById('newsletter-error');
    
    // Validate email
    const emailField = form.email;
    if (!validateField(emailField)) {
        return;
    }
    
    // Show loading state
    showLoadingState(submitBtn);
    hideMessages(successMsg, errorMsg);
    
    try {
        // Prepare form data
        const formData = {
            email: form.email.value.trim(),
            timestamp: new Date().toISOString(),
            type: 'newsletter'
        };
        
        // Submit to Firebase using FormHandlers
        if (typeof FormHandlers !== 'undefined') {
            await FormHandlers.handleNewsletter(formData);
        } else {
            await submitToFirebase('newsletters', formData);
        }
        
        // Track analytics
        if (typeof Analytics !== 'undefined') {
            Analytics.trackFormSubmission('newsletter', true);
        }
        
        // Show success message
        showSuccessMessage(successMsg);
        form.reset();
        
    } catch (error) {
        console.error('Newsletter submission error:', error);
        if (typeof ErrorHandler !== 'undefined') {
            ErrorHandler.logError(error, 'handleNewsletterSubmit');
        }
        showErrorMessage(errorMsg);
        
        // Track analytics
        if (typeof Analytics !== 'undefined') {
            Analytics.trackFormSubmission('newsletter', false);
        }
    } finally {
        hideLoadingState(submitBtn);
    }
}

// Submit data to Firebase
async function submitToFirebase(collection, data) {
    try {
        if (typeof FirebaseUtils !== 'undefined') {
            return await FirebaseUtils.submitData(collection, data);
        } else if (typeof firebase !== 'undefined' && firebase.firestore) {
            const db = firebase.firestore();
            return await db.collection(collection).add(data);
        } else {
            throw new Error('Firebase not initialized');
        }
    } catch (error) {
        ErrorHandler.logError(error, 'submitToFirebase');
        throw error;
    }
}

// Show loading state
function showLoadingState(button) {
    const btnText = button.querySelector('.btn-text');
    const btnLoading = button.querySelector('.btn-loading');
    
    if (btnText && btnLoading) {
        btnText.style.display = 'none';
        btnLoading.style.display = 'flex';
    }
    
    button.disabled = true;
}

// Hide loading state
function hideLoadingState(button) {
    const btnText = button.querySelector('.btn-text');
    const btnLoading = button.querySelector('.btn-loading');
    
    if (btnText && btnLoading) {
        btnText.style.display = 'inline';
        btnLoading.style.display = 'none';
    }
    
    button.disabled = false;
}

// Show success message
function showSuccessMessage(element) {
    element.style.display = 'block';
    element.scrollIntoView({ behavior: 'smooth', block: 'center' });
    
    // Hide after 5 seconds
    setTimeout(() => {
        element.style.display = 'none';
    }, 5000);
}

// Show error message
function showErrorMessage(element) {
    element.style.display = 'block';
    element.scrollIntoView({ behavior: 'smooth', block: 'center' });
    
    // Hide after 5 seconds
    setTimeout(() => {
        element.style.display = 'none';
    }, 5000);
}

// Hide messages
function hideMessages(successElement, errorElement) {
    if (successElement) successElement.style.display = 'none';
    if (errorElement) errorElement.style.display = 'none';
}

// FAQ functionality
function initializeFAQ() {
    const faqItems = document.querySelectorAll('.faq-item');
    
    faqItems.forEach(item => {
        const question = item.querySelector('.faq-question');
        const answer = item.querySelector('.faq-answer');
        
        question.addEventListener('click', function() {
            const isExpanded = this.getAttribute('aria-expanded') === 'true';
            
            // Close all other FAQ items
            faqItems.forEach(otherItem => {
                if (otherItem !== item) {
                    const otherQuestion = otherItem.querySelector('.faq-question');
                    const otherAnswer = otherItem.querySelector('.faq-answer');
                    
                    otherQuestion.setAttribute('aria-expanded', 'false');
                    otherAnswer.classList.remove('active');
                }
            });
            
            // Toggle current item
            if (isExpanded) {
                this.setAttribute('aria-expanded', 'false');
                answer.classList.remove('active');
            } else {
                this.setAttribute('aria-expanded', 'true');
                answer.classList.add('active');
            }
        });
        
        // Keyboard support
        question.addEventListener('keydown', function(e) {
            if (e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                this.click();
            }
        });
    });
}

// Scroll effects
function initializeScrollEffects() {
    // Parallax effect for hero section
    window.addEventListener('scroll', function() {
        const scrolled = window.pageYOffset;
        const heroImage = document.querySelector('.hero-image img');
        
        if (heroImage) {
            const rate = scrolled * -0.5;
            heroImage.style.transform = `translateY(${rate}px)`;
        }
    });
    
    // Reveal elements on scroll
    const observerOptions = {
        threshold: 0.1,
        rootMargin: '0px 0px -50px 0px'
    };
    
    const observer = new IntersectionObserver(function(entries) {
        entries.forEach(entry => {
            if (entry.isIntersecting) {
                entry.target.classList.add('revealed');
            }
        });
    }, observerOptions);
    
    // Observe elements for reveal effect
    const revealElements = document.querySelectorAll('.service-card, .gallery-item, .testimonial-card');
    revealElements.forEach(el => {
        observer.observe(el);
    });
}

// Lazy loading for images
function initializeLazyLoading() {
    const images = document.querySelectorAll('img[loading="lazy"]');
    
    if ('IntersectionObserver' in window) {
        const imageObserver = new IntersectionObserver(function(entries) {
            entries.forEach(entry => {
                if (entry.isIntersecting) {
                    const img = entry.target;
                    img.src = img.src || img.dataset.src;
                    img.classList.remove('lazy');
                    imageObserver.unobserve(img);
                }
            });
        });
        
        images.forEach(img => {
            imageObserver.observe(img);
        });
    } else {
        // Fallback for browsers without IntersectionObserver
        images.forEach(img => {
            img.src = img.src || img.dataset.src;
        });
    }
}

// Utility functions
function debounce(func, wait) {
    let timeout;
    return function executedFunction(...args) {
        const later = () => {
            clearTimeout(timeout);
            func(...args);
        };
        clearTimeout(timeout);
        timeout = setTimeout(later, wait);
    };
}

// Throttle function for scroll events
function throttle(func, limit) {
    let inThrottle;
    return function() {
        const args = arguments;
        const context = this;
        if (!inThrottle) {
            func.apply(context, args);
            inThrottle = true;
            setTimeout(() => inThrottle = false, limit);
        }
    };
}

// Error handling
window.addEventListener('error', function(e) {
    console.error('JavaScript error:', e.error);
});

// Unhandled promise rejection handling
window.addEventListener('unhandledrejection', function(e) {
    console.error('Unhandled promise rejection:', e.reason);
});

// Service Worker registration (for PWA features)
if ('serviceWorker' in navigator) {
    window.addEventListener('load', function() {
        navigator.serviceWorker.register('/sw.js')
            .then(function(registration) {
                console.log('ServiceWorker registration successful');
            })
            .catch(function(err) {
                console.log('ServiceWorker registration failed');
            });
    });
}