# Mega Services - Luxury Tourism Website

A modern, responsive website for Mega Services, a luxury tourism company located in Ain Sokhna, Egypt. Built with clean HTML5, CSS3, and vanilla JavaScript, featuring Firebase integration for form submissions.

## 🚀 Features

### Structure & Performance
- ✅ Separated HTML, CSS, and JavaScript files
- ✅ Optimized for performance with lazy loading
- ✅ SEO optimized with meta tags and Open Graph
- ✅ Clean, semantic HTML structure

### Firebase Integration
- ✅ Firebase Firestore database integration
- ✅ Form submissions (Booking, Contact, Newsletter)
- ✅ Real-time data storage
- ✅ Error handling and logging
- ✅ Loading states and user feedback

### UI/UX Enhancements
- ✅ Smooth scrolling navigation
- ✅ AOS (Animate On Scroll) animations
- ✅ Responsive design for all devices
- ✅ Touch-friendly interactions
- ✅ Luxury design with gold tones

### Accessibility & Best Practices
- ✅ ARIA labels and attributes
- ✅ Keyboard navigation support
- ✅ Screen reader friendly
- ✅ High contrast mode support
- ✅ Focus management
- ✅ Alt tags for all images

## 📁 Project Structure

```
mega-services-website/
├── index.html              # Main HTML file
├── style.css               # CSS styles
├── main.js                 # JavaScript functionality
├── firebase-config.js      # Firebase configuration
├── README.md              # Project documentation
└── assets/
    └── images/            # Image assets
        └── placeholder.txt # Image specifications
```

## 🛠️ Setup Instructions

### 1. Firebase Setup
1. Create a Firebase project at [console.firebase.google.com](https://console.firebase.google.com)
2. Enable Firestore Database
3. Update `firebase-config.js` with your Firebase configuration:

```javascript
const firebaseConfig = {
    apiKey: "your-api-key-here",
    authDomain: "your-project-id.firebaseapp.com",
    projectId: "your-project-id",
    storageBucket: "your-project-id.appspot.com",
    messagingSenderId: "your-sender-id",
    appId: "your-app-id",
    measurementId: "your-measurement-id"
};
```

### 2. Firestore Security Rules
Set up Firestore security rules to allow form submissions:

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /{document=**} {
      allow read, write: if true; // For development only
    }
  }
}
```

### 3. Image Assets
Add the following images to the `assets/images/` folder:
- Hero image (1200x800px)
- Gallery images (600x400px each)
- Service icons (SVG format)
- Testimonial photos (120x120px)
- Social media icons (SVG format)

## 🎨 Design Features

### Color Palette
- Primary Gold: #D4AF37
- Secondary Gold: #B8860B
- Accent Gold: #FFD700
- White: #FFFFFF
- Light Gray: #F8F9FA

### Typography
- Primary Font: Playfair Display (serif)
- Secondary Font: Inter (sans-serif)

### Responsive Breakpoints
- Mobile: < 768px
- Tablet: 768px - 1024px
- Desktop: > 1024px

## 📱 Sections

1. **Hero Section** - Main landing area with call-to-action
2. **Services** - Six premium service offerings
3. **Gallery** - Image showcase with hover effects
4. **Booking** - Contact form for service inquiries
5. **Testimonials** - Customer reviews and feedback
6. **FAQ** - Frequently asked questions with accordion
7. **Contact** - Contact information and message form
8. **Newsletter** - Email subscription form

## 🔧 Customization

### Adding New Services
1. Add service card HTML in the services section
2. Update CSS grid if needed
3. Add corresponding icon to assets

### Modifying Forms
1. Update form fields in HTML
2. Add validation in `main.js`
3. Update Firebase collection name in `firebase-config.js`

### Styling Changes
1. Modify CSS variables in `:root` selector
2. Update component styles in `style.css`
3. Test responsive design across devices

## 🚀 Performance Optimization

- Lazy loading for images
- Minified CSS and JavaScript
- Optimized images (WebP format recommended)
- Efficient CSS animations
- Debounced scroll events

## 🔒 Security Considerations

- Form validation on both client and server side
- Firebase security rules for data protection
- Input sanitization
- Error handling without exposing sensitive data

## 📊 Analytics Integration

The website includes Google Analytics integration points:
- Form submission tracking
- Page view tracking
- User interaction tracking

## 🌐 Browser Support

- Chrome 60+
- Firefox 60+
- Safari 12+
- Edge 79+
- Mobile browsers (iOS Safari, Chrome Mobile)

## 📈 SEO Features

- Semantic HTML structure
- Meta descriptions and keywords
- Open Graph tags for social sharing
- Structured data markup ready
- Fast loading times
- Mobile-first responsive design

## 🐛 Troubleshooting

### Common Issues

1. **Firebase not working**: Check configuration and internet connection
2. **Forms not submitting**: Verify Firebase rules and configuration
3. **Images not loading**: Ensure correct file paths and formats
4. **Animations not working**: Check AOS library loading

### Debug Mode
Enable console logging by setting `localStorage.setItem('debug', 'true')` in browser console.

## 📞 Support

For technical support or customization requests, contact:
- Email: info@megaservices-egypt.com
- Phone: +20 123 456 7890

## 📄 License

This project is proprietary to Mega Services. All rights reserved.

---

**Mega Services** - Luxury Tourism in Ain Sokhna, Egypt