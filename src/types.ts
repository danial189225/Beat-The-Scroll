export type AppTab = 'home' | 'timer' | 'places' | 'favourites';

export type PlaceCategory = 'library' | 'centre' | 'cafe';

export type PlacesViewState = 'normal' | 'loading' | 'gps-off' | 'offline' | 'empty';

export interface StudyPlace {
  id: string;
  name: string;
  sector: string;
  category: PlaceCategory;
  categoryLabel: string;
  lat: number;
  lng: number;
  defaultDistanceKm: number;
  rating: number;
  reviewCount: number;
  amenities: string;
  highlight: string;
  openUntil: string;
  imageUrl: string;
  pinPosition: { top: string; left: string };
}

export interface UserProfile {
  uid: string;
  displayName: string;
  email: string;
  photoUrl?: string;
  xp: number;
  streakDays: number;
  level: number;
  levelTitle: string;
  dailyGoalMins: number;
  todayFocusMins: number;
  challengeAccepted: boolean;
  challengeCompleted: boolean;
  badges: string[];
}

export interface FocusSession {
  id: string;
  userId: string;
  subject: string;
  durationMins: number;
  placeId: string;
  placeName: string;
  geofenceBonus: boolean;
  xpEarned: number;
  status: 'completed' | 'abandoned';
  completedAtLabel: string;
}

export interface FavouritePlace {
  userId: string;
  placeId: string;
  placeName: string;
  sector: string;
  category: PlaceCategory;
  rating: number;
  distanceKm: number;
  highlight: string;
}

export interface PlaceReview {
  id: string;
  placeId: string;
  authorUid: string;
  authorName: string;
  rating: number;
  comment: string;
  createdAtLabel?: string;
}

// Validation constants synchronized with firebase-blueprint.json & firestore.rules
export const VALID_ID_REGEX = /^[a-zA-Z0-9_-]+$/;
export const MAX_DISPLAY_NAME_LEN = 80;
export const MAX_EMAIL_LEN = 120;
export const MAX_SUBJECT_LEN = 60;
export const MIN_REVIEW_LEN = 10;
export const MAX_REVIEW_LEN = 500;
export const MAX_BADGES_COUNT = 10;

export function sanitizeId(raw: string): string {
  return raw.replace(/[^a-zA-Z0-9_-]/g, '-').slice(0, 128) || 'item';
}

export function clampReviewComment(text: string): string {
  return text.trim().slice(0, MAX_REVIEW_LEN);
}
