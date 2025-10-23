// Replace the placeholders below with your Firebase project settings.
// This file initializes Firebase and exports a helper to save to a collection.

import { initializeApp } from 'https://www.gstatic.com/firebasejs/10.13.1/firebase-app.js';
import { getFirestore, collection, addDoc, serverTimestamp } from 'https://www.gstatic.com/firebasejs/10.13.1/firebase-firestore.js';

// You can optionally switch to Realtime Database if preferred.
// import { getDatabase, ref, push, serverTimestamp as rtdbTimestamp } from 'https://www.gstatic.com/firebasejs/10.13.1/firebase-database.js';

const firebaseConfig = {
  apiKey: "YOUR_API_KEY",
  authDomain: "YOUR_AUTH_DOMAIN",
  projectId: "YOUR_PROJECT_ID",
  storageBucket: "YOUR_STORAGE_BUCKET",
  messagingSenderId: "YOUR_SENDER_ID",
  appId: "YOUR_APP_ID"
};

const app = initializeApp(firebaseConfig);
const db = getFirestore(app);

export async function saveToCollection(collectionName, data) {
  // Prefer serverTimestamp when available; also keep client createdAt fallback if passed
  const docData = { ...data, createdAtServer: serverTimestamp() };
  await addDoc(collection(db, collectionName), docData);
}
