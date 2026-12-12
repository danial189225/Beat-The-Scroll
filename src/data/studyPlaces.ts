import type { PlaceReview, StudyPlace } from '../types';

export const HERO_WELCOME_IMAGE = '/src/assets/images/hero_study_welcome_1797057073157.jpg';
export const STUDENT_AVATAR_IMAGE = '/src/assets/images/avatar_student_1797057071744.jpg';
export const ISLAMABAD_MAP_IMAGE = '/src/assets/images/map_islamabad_1797057071591.jpg';
export const PLACE_LIBRARY_IMAGE = '/src/assets/images/place_nust_library_1797057072372.jpg';
export const PLACE_CAFE_IMAGE = '/src/assets/images/place_f6_cafe_1797057072854.jpg';

// Default user coordinates in Sector H-12, Islamabad
export const DEFAULT_ISB_COORDS = {
  lat: 33.6425,
  lng: 72.993,
};

export function haversineKm(lat1: number, lon1: number, lat2: number, lon2: number): number {
  const toRad = (deg: number) => (deg * Math.PI) / 180;
  const R = 6371;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  return Math.round(R * c * 10) / 10;
}

export const ISLAMABAD_STUDY_PLACES: StudyPlace[] = [
  {
    id: 'nust-central-library',
    name: 'NUST Central Library',
    sector: 'Sector H-12',
    category: 'library',
    categoryLabel: 'Library',
    lat: 33.6462,
    lng: 72.9998,
    defaultDistanceKm: 0.8,
    rating: 4.8,
    reviewCount: 124,
    amenities: 'Eduroam Wi-Fi · Outlets · Silent',
    highlight: 'Quiet',
    openUntil: 'Open 11 PM',
    imageUrl: PLACE_LIBRARY_IMAGE,
    pinPosition: { top: '20%', left: '14%' },
  },
  {
    id: 'islamabad-public-library',
    name: 'Islamabad Public Library',
    sector: 'Sector H-9',
    category: 'centre',
    categoryLabel: 'Study Centre',
    lat: 33.658,
    lng: 73.012,
    defaultDistanceKm: 1.9,
    rating: 4.6,
    reviewCount: 89,
    amenities: 'Wi-Fi · AC Hall · Quiet',
    highlight: 'AC Hall',
    openUntil: 'Open 9 PM',
    imageUrl: PLACE_LIBRARY_IMAGE,
    pinPosition: { top: '46%', left: '54%' },
  },
  {
    id: 'margalla-brew-cafe',
    name: 'Margalla Brew Café',
    sector: 'Sector F-6 Markaz',
    category: 'cafe',
    categoryLabel: 'Café',
    lat: 33.7295,
    lng: 73.0755,
    defaultDistanceKm: 3.4,
    rating: 4.5,
    reviewCount: 67,
    amenities: 'Fiber Wi-Fi · Booth Outlets',
    highlight: 'Outlets',
    openUntil: 'Open 1 AM',
    imageUrl: PLACE_CAFE_IMAGE,
    pinPosition: { top: '68%', left: '72%' },
  },
  {
    id: 'national-library-pakistan',
    name: 'National Library of Pakistan',
    sector: 'Sector G-5',
    category: 'library',
    categoryLabel: 'Library',
    lat: 33.7235,
    lng: 73.095,
    defaultDistanceKm: 4.2,
    rating: 4.9,
    reviewCount: 158,
    amenities: 'Research Wing · Silent · Lockers',
    highlight: 'Silent Wing',
    openUntil: 'Open 8 PM',
    imageUrl: PLACE_LIBRARY_IMAGE,
    pinPosition: { top: '32%', left: '78%' },
  },
  {
    id: 'fast-learning-commons',
    name: 'FAST Study Commons',
    sector: 'Sector H-11',
    category: 'centre',
    categoryLabel: 'Study Centre',
    lat: 33.656,
    lng: 73.0155,
    defaultDistanceKm: 2.3,
    rating: 4.7,
    reviewCount: 94,
    amenities: 'Dual Screens · Group Pods · Wi-Fi',
    highlight: '24/7 Finals',
    openUntil: 'Open 10 PM',
    imageUrl: PLACE_LIBRARY_IMAGE,
    pinPosition: { top: '56%', left: '34%' },
  },
  {
    id: 'f7-roastery-lounge',
    name: 'Kohsar Study Lounge',
    sector: 'Sector F-7 Markaz',
    category: 'cafe',
    categoryLabel: 'Café',
    lat: 33.7215,
    lng: 73.0565,
    defaultDistanceKm: 5.1,
    rating: 4.4,
    reviewCount: 52,
    amenities: 'Fast Wi-Fi · Espresso · Desk Lamps',
    highlight: 'Late Hours',
    openUntil: 'Open 12 AM',
    imageUrl: PLACE_CAFE_IMAGE,
    pinPosition: { top: '74%', left: '46%' },
  },
];

export const DEFAULT_REVIEWS_BY_PLACE: Record<string, PlaceReview[]> = {
  'nust-central-library': [
    {
      id: 'seed-1',
      placeId: 'nust-central-library',
      authorUid: 'seed-ayesha',
      authorName: 'Ayesha Khan · SEECS',
      rating: 5,
      comment: 'Second-floor silent zone has outlets at every desk and zero distractions.',
      createdAtLabel: '2 days ago',
    },
    {
      id: 'seed-2',
      placeId: 'nust-central-library',
      authorUid: 'seed-bilal',
      authorName: 'Bilal Ahmed · FAST ISB',
      rating: 4.5,
      comment: 'Great Wi-Fi stability for late evening exam prep. Gets busy around 4 PM.',
      createdAtLabel: '5 days ago',
    },
  ],
  'islamabad-public-library': [
    {
      id: 'seed-3',
      placeId: 'islamabad-public-library',
      authorUid: 'seed-zainab',
      authorName: 'Zainab Malik · NDU',
      rating: 5,
      comment: 'Peaceful reading rooms with reliable air conditioning and plenty of natural light.',
      createdAtLabel: '3 days ago',
    },
  ],
  'margalla-brew-cafe': [
    {
      id: 'seed-4',
      placeId: 'margalla-brew-cafe',
      authorUid: 'seed-omar',
      authorName: 'Omar Farooq · COMSATS',
      rating: 4.5,
      comment: 'Corner timber booths have universal sockets and steady fiber Wi-Fi until 1 AM.',
      createdAtLabel: '1 day ago',
    },
  ],
  'national-library-pakistan': [
    {
      id: 'seed-5',
      placeId: 'national-library-pakistan',
      authorUid: 'seed-sana',
      authorName: 'Sana Tariq · QAU',
      rating: 5,
      comment: 'Unmatched silence for thesis writing. Geofence bonus triggers right inside the main hall.',
      createdAtLabel: '4 days ago',
    },
  ],
  'fast-learning-commons': [
    {
      id: 'seed-6',
      placeId: 'fast-learning-commons',
      authorUid: 'seed-hamza-k',
      authorName: 'Usman Raza · FAST ISB',
      rating: 4.5,
      comment: 'Great power backup during load-shedding and fast Eduroam speeds.',
      createdAtLabel: '6 days ago',
    },
  ],
  'f7-roastery-lounge': [
    {
      id: 'seed-7',
      placeId: 'f7-roastery-lounge',
      authorUid: 'seed-hira',
      authorName: 'Hira Siddiqui · Bahria',
      rating: 4.5,
      comment: 'Warm desk lamps and quiet acoustic music—ideal for evening problem sets.',
      createdAtLabel: '1 week ago',
    },
  ],
};
