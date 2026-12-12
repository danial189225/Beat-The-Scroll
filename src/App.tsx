import { useCallback, useEffect, useMemo, useState } from 'react';
import { onAuthStateChanged, signOut, type User } from 'firebase/auth';
import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  limit,
  onSnapshot,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  type Timestamp,
} from 'firebase/firestore';
import { ErrorBoundary } from './components/ErrorBoundary';
import { FocusTimer } from './components/FocusTimer';
import { HomeDashboard } from './components/HomeDashboard';
import { LoginWelcome } from './components/LoginWelcome';
import { NavigationShell } from './components/NavigationShell';
import { NearbyStudyPlaces } from './components/NearbyStudyPlaces';
import { PlaceDetailsFavourites } from './components/PlaceDetailsFavourites';
import {
  DEFAULT_REVIEWS_BY_PLACE,
  ISLAMABAD_STUDY_PLACES,
  STUDENT_AVATAR_IMAGE,
} from './data/studyPlaces';
import { auth, db, handleFirestoreError, OperationType } from './firebase';
import {
  MAX_DISPLAY_NAME_LEN,
  MAX_EMAIL_LEN,
  MAX_REVIEW_LEN,
  MAX_SUBJECT_LEN,
  sanitizeId,
  type AppTab,
  type FavouritePlace,
  type FocusSession,
  type PlaceReview,
  type StudyPlace,
  type UserProfile,
} from './types';

function createInitialProfile(uid: string, displayName: string, email: string, photoUrl?: string): UserProfile {
  return {
    uid: sanitizeId(uid),
    displayName: (displayName || 'Hamza Tariq').slice(0, MAX_DISPLAY_NAME_LEN),
    email: (email || 'hamza.tariq@seecs.edu.pk').slice(0, MAX_EMAIL_LEN),
    photoUrl: photoUrl || STUDENT_AVATAR_IMAGE,
    xp: 1420,
    streakDays: 12,
    level: 7,
    levelTitle: 'Focus Scholar',
    dailyGoalMins: 120,
    todayFocusMins: 95,
    challengeAccepted: false,
    challengeCompleted: false,
    badges: ['deep-worker', 'scroll-beater', 'early-bird'],
  };
}

function createInitialFavourites(userId: string): FavouritePlace[] {
  const nust = ISLAMABAD_STUDY_PLACES[0];
  const margalla = ISLAMABAD_STUDY_PLACES[2];
  return [
    {
      userId,
      placeId: nust.id,
      placeName: nust.name,
      sector: nust.sector,
      category: nust.category,
      rating: nust.rating,
      distanceKm: nust.defaultDistanceKm,
      highlight: nust.highlight,
    },
    {
      userId,
      placeId: margalla.id,
      placeName: margalla.name,
      sector: margalla.sector,
      category: margalla.category,
      rating: margalla.rating,
      distanceKm: margalla.defaultDistanceKm,
      highlight: margalla.highlight,
    },
  ];
}

function computeLevel(xp: number): { level: number; levelTitle: string } {
  const level = Math.max(1, Math.floor(xp / 200) + 1);
  if (level >= 12) return { level, levelTitle: 'Deep Work Master' };
  if (level >= 9) return { level, levelTitle: 'Flow Architect' };
  if (level >= 7) return { level, levelTitle: 'Focus Scholar' };
  if (level >= 4) return { level, levelTitle: 'Scroll Breaker' };
  return { level, levelTitle: 'Focus Initiate' };
}

function AppContent() {
  const [authReady, setAuthReady] = useState(false);
  const [firebaseUser, setFirebaseUser] = useState<User | null>(null);
  const [isDemoMode, setIsDemoMode] = useState(false);

  const [activeTab, setActiveTab] = useState<AppTab>('home');
  const [placeMode, setPlaceMode] = useState<'details' | 'favourites'>('details');
  const [timerPresetMins, setTimerPresetMins] = useState<number>(45);

  const [profile, setProfile] = useState<UserProfile>(() =>
    createInitialProfile('demo-hamza', 'Hamza Tariq', 'hamza.tariq@seecs.edu.pk'),
  );
  const [sessions, setSessions] = useState<FocusSession[]>([]);
  const [favourites, setFavourites] = useState<FavouritePlace[]>(() =>
    createInitialFavourites('demo-hamza'),
  );
  const [liveReviews, setLiveReviews] = useState<PlaceReview[]>([]);
  const [demoReviewsByPlace, setDemoReviewsByPlace] = useState<Record<string, PlaceReview[]>>(
    DEFAULT_REVIEWS_BY_PLACE,
  );

  const [selectedPlace, setSelectedPlace] = useState<StudyPlace>(ISLAMABAD_STUDY_PLACES[0]);
  const [selectedPlaceDistanceKm, setSelectedPlaceDistanceKm] = useState<number>(
    ISLAMABAD_STUDY_PLACES[0].defaultDistanceKm,
  );
  const [activeStudySpot, setActiveStudySpot] = useState<StudyPlace>(
    ISLAMABAD_STUDY_PLACES[3], // National Library of Pakistan (matches Focus_Timer.html)
  );

  // Subscribe to Firebase Auth state
  useEffect(() => {
    const unsubscribe = onAuthStateChanged(auth, (user) => {
      setFirebaseUser(user);
      if (user) {
        setIsDemoMode(false);
      }
      setAuthReady(true);
    });
    return unsubscribe;
  }, []);

  // Load or bootstrap user profile & sessions on Firebase login
  useEffect(() => {
    if (!authReady || !firebaseUser) return;
    let cancelled = false;
    const uid = firebaseUser.uid;

    async function loadUserWorkspace() {
      const userDocPath = `users/${uid}`;
      const userRef = doc(db, 'users', uid);
      try {
        const snap = await getDoc(userRef);
        if (cancelled) return;

        if (!snap.exists()) {
          const starter = createInitialProfile(
            uid,
            firebaseUser!.displayName || 'Hamza Tariq',
            firebaseUser!.email || 'student@seecs.edu.pk',
            firebaseUser!.photoURL || undefined,
          );

          await setDoc(userRef, {
            uid: starter.uid,
            displayName: starter.displayName,
            email: starter.email,
            photoUrl: starter.photoUrl || '',
            xp: starter.xp,
            streakDays: starter.streakDays,
            level: starter.level,
            levelTitle: starter.levelTitle,
            dailyGoalMins: starter.dailyGoalMins,
            todayFocusMins: starter.todayFocusMins,
            challengeAccepted: starter.challengeAccepted,
            challengeCompleted: starter.challengeCompleted,
            badges: starter.badges,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          });

          // Seed the two default favourites once for brand-new user accounts
          const initialFavs = createInitialFavourites(uid);
          for (const fav of initialFavs) {
            await setDoc(doc(db, 'users', uid, 'favourites', fav.placeId), {
              ...fav,
              savedAt: serverTimestamp(),
            });
          }

          if (!cancelled) setProfile(starter);
        } else {
          const data = snap.data();
          if (!cancelled) {
            setProfile({
              uid: String(data.uid || uid),
              displayName: String(data.displayName || firebaseUser!.displayName || 'Student'),
              email: String(data.email || firebaseUser!.email || ''),
              photoUrl: data.photoUrl ? String(data.photoUrl) : undefined,
              xp: Number(data.xp ?? 0),
              streakDays: Number(data.streakDays ?? 0),
              level: Number(data.level ?? 1),
              levelTitle: String(data.levelTitle || 'Focus Scholar'),
              dailyGoalMins: Number(data.dailyGoalMins ?? 120),
              todayFocusMins: Number(data.todayFocusMins ?? 0),
              challengeAccepted: Boolean(data.challengeAccepted),
              challengeCompleted: Boolean(data.challengeCompleted),
              badges: Array.isArray(data.badges) ? data.badges.map(String) : [],
            });
          }
        }
      } catch (error) {
        handleFirestoreError(error, OperationType.GET, userDocPath);
      }

      // Load recent focus sessions (one-time bounded, owner-scoped query)
      const sessionsPath = `users/${uid}/sessions`;
      try {
        const q = query(
          collection(db, 'users', uid, 'sessions'),
          where('userId', '==', uid),
          limit(20),
        );
        const sessionsSnap = await getDocs(q);
        if (cancelled) return;
        const loadedWithTime = sessionsSnap.docs.map((d) => {
          const data = d.data();
          const ts = data.completedAt as Timestamp | undefined;
          const timeMs = ts?.toMillis ? ts.toMillis() : 0;
          const session: FocusSession = {
            id: d.id,
            userId: String(data.userId || uid),
            subject: String(data.subject || 'Focus Session'),
            durationMins: Number(data.durationMins ?? 25),
            placeId: String(data.placeId || ''),
            placeName: String(data.placeName || 'Islamabad'),
            geofenceBonus: Boolean(data.geofenceBonus),
            xpEarned: Number(data.xpEarned ?? 0),
            status: data.status === 'abandoned' ? 'abandoned' : 'completed',
            completedAtLabel: ts?.toDate
              ? ts.toDate().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
              : 'Just now',
          };
          return { session, timeMs };
        });
        loadedWithTime.sort((a, b) => b.timeMs - a.timeMs);
        setSessions(loadedWithTime.map((entry) => entry.session));
      } catch (error) {
        handleFirestoreError(error, OperationType.LIST, sessionsPath);
      }
    }

    void loadUserWorkspace();
    return () => {
      cancelled = true;
    };
  }, [authReady, firebaseUser]);

  // Live favourites listener when authenticated
  useEffect(() => {
    if (!authReady || !firebaseUser) return;
    const uid = firebaseUser.uid;
    const favsPath = `users/${uid}/favourites`;
    const q = query(
      collection(db, 'users', uid, 'favourites'),
      where('userId', '==', uid),
      limit(50),
    );

    const unsubscribe = onSnapshot(
      q,
      (snap) => {
        const next: FavouritePlace[] = snap.docs.map((d) => {
          const data = d.data();
          return {
            userId: String(data.userId || uid),
            placeId: String(data.placeId || d.id),
            placeName: String(data.placeName || ''),
            sector: String(data.sector || ''),
            category:
              data.category === 'centre' || data.category === 'cafe' ? data.category : 'library',
            rating: Number(data.rating ?? 4.5),
            distanceKm: Number(data.distanceKm ?? 1.0),
            highlight: String(data.highlight || 'Quiet'),
          };
        });
        setFavourites(next);
      },
      (error) => {
        handleFirestoreError(error, OperationType.LIST, favsPath);
      },
    );

    return unsubscribe;
  }, [authReady, firebaseUser]);

  // Live reviews listener for the currently selected place when authenticated
  useEffect(() => {
    if (!authReady || !firebaseUser) {
      setLiveReviews([]);
      return;
    }
    const placeId = sanitizeId(selectedPlace.id);
    const reviewsPath = `places/${placeId}/reviews`;
    const q = query(
      collection(db, 'places', placeId, 'reviews'),
      where('placeId', '==', placeId),
      limit(30),
    );

    const unsubscribe = onSnapshot(
      q,
      (snap) => {
        const itemsWithTime = snap.docs.map((d) => {
          const data = d.data();
          const ts = data.createdAt as Timestamp | undefined;
          const timeMs = ts?.toMillis ? ts.toMillis() : 0;
          const review: PlaceReview = {
            id: d.id,
            placeId: String(data.placeId || placeId),
            authorUid: String(data.authorUid || ''),
            authorName: String(data.authorName || 'Student'),
            rating: Number(data.rating ?? 5),
            comment: String(data.comment || ''),
          };
          return { review, timeMs };
        });
        itemsWithTime.sort((a, b) => b.timeMs - a.timeMs);
        setLiveReviews(itemsWithTime.map((entry) => entry.review));
      },
      (error) => {
        handleFirestoreError(error, OperationType.LIST, reviewsPath);
      },
    );

    return unsubscribe;
  }, [authReady, firebaseUser, selectedPlace.id]);

  const combinedReviews = useMemo(() => {
    if (firebaseUser) {
      const seeded = DEFAULT_REVIEWS_BY_PLACE[selectedPlace.id] || [];
      return [...liveReviews, ...seeded];
    }
    return demoReviewsByPlace[selectedPlace.id] || [];
  }, [firebaseUser, liveReviews, demoReviewsByPlace, selectedPlace.id]);

  const handleAcceptChallenge = useCallback(async () => {
    setProfile((prev) => ({ ...prev, challengeAccepted: true }));
    if (firebaseUser) {
      const path = `users/${firebaseUser.uid}`;
      try {
        await updateDoc(doc(db, 'users', firebaseUser.uid), {
          challengeAccepted: true,
          updatedAt: serverTimestamp(),
        });
      } catch (error) {
        handleFirestoreError(error, OperationType.UPDATE, path);
      }
    }
  }, [firebaseUser]);

  const handleCompleteSession = useCallback(
    async (payload: {
      subject: string;
      durationMins: number;
      xpEarned: number;
      geofenceBonus: boolean;
      uninterrupted: boolean;
    }) => {
      const challengeHit =
        profile.challengeAccepted &&
        !profile.challengeCompleted &&
        payload.durationMins >= 45 &&
        payload.uninterrupted;
      const bonusChallengeXp = challengeHit ? 150 : 0;
      const totalXpGain = payload.xpEarned + bonusChallengeXp;

      const nextXp = profile.xp + totalXpGain;
      const nextTodayMins = Math.min(1440, profile.todayFocusMins + payload.durationMins);
      const nextLevelInfo = computeLevel(nextXp);

      setProfile((prev) => ({
        ...prev,
        xp: nextXp,
        todayFocusMins: nextTodayMins,
        level: nextLevelInfo.level,
        levelTitle: nextLevelInfo.levelTitle,
        challengeCompleted: prev.challengeCompleted || challengeHit,
      }));

      const newSessionId = sanitizeId(`sess_${Date.now()}`);
      const newSession: FocusSession = {
        id: newSessionId,
        userId: profile.uid,
        subject: payload.subject.slice(0, MAX_SUBJECT_LEN),
        durationMins: payload.durationMins,
        placeId: activeStudySpot.id,
        placeName: activeStudySpot.name,
        geofenceBonus: payload.geofenceBonus,
        xpEarned: totalXpGain,
        status: 'completed',
        completedAtLabel: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
      };

      setSessions((prev) => [newSession, ...prev]);

      if (firebaseUser) {
        const uid = firebaseUser.uid;
        try {
          await setDoc(doc(db, 'users', uid, 'sessions', newSessionId), {
            userId: uid,
            subject: newSession.subject,
            durationMins: newSession.durationMins,
            placeId: newSession.placeId,
            placeName: newSession.placeName,
            geofenceBonus: newSession.geofenceBonus,
            xpEarned: Math.min(500, totalXpGain),
            status: 'completed',
            completedAt: serverTimestamp(),
          });
        } catch (error) {
          handleFirestoreError(error, OperationType.CREATE, `users/${uid}/sessions/${newSessionId}`);
        }

        try {
          await updateDoc(doc(db, 'users', uid), {
            xp: nextXp,
            todayFocusMins: nextTodayMins,
            level: nextLevelInfo.level,
            levelTitle: nextLevelInfo.levelTitle,
            challengeCompleted: profile.challengeCompleted || challengeHit,
            updatedAt: serverTimestamp(),
          });
        } catch (error) {
          handleFirestoreError(error, OperationType.UPDATE, `users/${uid}`);
        }
      }
    },
    [profile, activeStudySpot, firebaseUser],
  );

  const handleAbandonSession = useCallback(
    async (payload: { subject: string; durationMins: number }) => {
      const newSessionId = sanitizeId(`sess_${Date.now()}`);
      const abandoned: FocusSession = {
        id: newSessionId,
        userId: profile.uid,
        subject: payload.subject.slice(0, MAX_SUBJECT_LEN),
        durationMins: payload.durationMins,
        placeId: activeStudySpot.id,
        placeName: activeStudySpot.name,
        geofenceBonus: false,
        xpEarned: 0,
        status: 'abandoned',
        completedAtLabel: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
      };

      setSessions((prev) => [abandoned, ...prev]);

      if (firebaseUser) {
        const uid = firebaseUser.uid;
        try {
          await setDoc(doc(db, 'users', uid, 'sessions', newSessionId), {
            userId: uid,
            subject: abandoned.subject,
            durationMins: abandoned.durationMins,
            placeId: abandoned.placeId,
            placeName: abandoned.placeName,
            geofenceBonus: false,
            xpEarned: 0,
            status: 'abandoned',
            completedAt: serverTimestamp(),
          });
        } catch (error) {
          handleFirestoreError(error, OperationType.CREATE, `users/${uid}/sessions/${newSessionId}`);
        }
      }
    },
    [profile.uid, activeStudySpot, firebaseUser],
  );

  const handleToggleFavourite = useCallback(
    async (place: StudyPlace, distanceKm: number) => {
      const exists = favourites.some((f) => f.placeId === place.id);
      if (firebaseUser) {
        const uid = firebaseUser.uid;
        const favPath = `users/${uid}/favourites/${place.id}`;
        try {
          if (exists) {
            await deleteDoc(doc(db, 'users', uid, 'favourites', place.id));
          } else {
            await setDoc(doc(db, 'users', uid, 'favourites', place.id), {
              userId: uid,
              placeId: place.id,
              placeName: place.name.slice(0, 120),
              sector: place.sector.slice(0, 80),
              category: place.category,
              rating: place.rating,
              distanceKm,
              highlight: place.highlight.slice(0, 80),
              savedAt: serverTimestamp(),
            });
          }
        } catch (error) {
          handleFirestoreError(
            error,
            exists ? OperationType.DELETE : OperationType.CREATE,
            favPath,
          );
        }
      } else {
        setFavourites((prev) =>
          exists
            ? prev.filter((f) => f.placeId !== place.id)
            : [
                ...prev,
                {
                  userId: profile.uid,
                  placeId: place.id,
                  placeName: place.name,
                  sector: place.sector,
                  category: place.category,
                  rating: place.rating,
                  distanceKm,
                  highlight: place.highlight,
                },
              ],
        );
      }
    },
    [favourites, firebaseUser, profile.uid],
  );

  const handleSubmitReview = useCallback(
    async (placeId: string, rating: number, comment: string) => {
      const safePlaceId = sanitizeId(placeId);
      const cleanComment = comment.trim().slice(0, MAX_REVIEW_LEN);
      const authorLabel = `${profile.displayName.slice(0, 60)} · You`;
      const reviewId = sanitizeId(`rev_${Date.now()}`);

      if (firebaseUser) {
        const uid = firebaseUser.uid;
        const path = `places/${safePlaceId}/reviews/${reviewId}`;
        try {
          await setDoc(doc(db, 'places', safePlaceId, 'reviews', reviewId), {
            placeId: safePlaceId,
            authorUid: uid,
            authorName: authorLabel.slice(0, 80),
            rating,
            comment: cleanComment,
            createdAt: serverTimestamp(),
          });
        } catch (error) {
          handleFirestoreError(error, OperationType.CREATE, path);
        }
      } else {
        const newReview: PlaceReview = {
          id: reviewId,
          placeId: safePlaceId,
          authorUid: profile.uid,
          authorName: authorLabel,
          rating,
          comment: cleanComment,
          createdAtLabel: 'Just now',
        };
        setDemoReviewsByPlace((prev) => ({
          ...prev,
          [safePlaceId]: [newReview, ...(prev[safePlaceId] || [])],
        }));
      }
    },
    [firebaseUser, profile.displayName, profile.uid],
  );

  const handleDeleteReview = useCallback(
    async (placeId: string, reviewId: string) => {
      const safePlaceId = sanitizeId(placeId);
      const safeReviewId = sanitizeId(reviewId);
      if (firebaseUser) {
        const path = `places/${safePlaceId}/reviews/${safeReviewId}`;
        try {
          await deleteDoc(doc(db, 'places', safePlaceId, 'reviews', safeReviewId));
        } catch (error) {
          handleFirestoreError(error, OperationType.DELETE, path);
        }
      } else {
        setDemoReviewsByPlace((prev) => ({
          ...prev,
          [safePlaceId]: (prev[safePlaceId] || []).filter((r) => r.id !== safeReviewId),
        }));
      }
    },
    [firebaseUser],
  );

  async function handleSignOut() {
    if (firebaseUser) {
      await signOut(auth);
    }
    setIsDemoMode(false);
    setActiveTab('home');
  }

  if (!authReady) {
    return (
      <div className="min-h-screen bg-dark-surface text-dark-on-surface flex items-center justify-center">
        <div className="flex flex-col items-center gap-3">
          <div className="w-10 h-10 rounded-full border-2 border-dark-primary border-t-transparent animate-spin" />
          <span className="font-label text-xs text-dark-on-surface-variant">
            Loading BEAT THE SCROLL...
          </span>
        </div>
      </div>
    );
  }

  if (!firebaseUser && !isDemoMode) {
    return (
      <LoginWelcome
        onContinueDemo={() => {
          setIsDemoMode(true);
          setActiveTab('home');
        }}
      />
    );
  }

  return (
    <NavigationShell
      activeTab={activeTab}
      onSelectTab={(tab) => {
        if (tab === 'favourites') {
          setPlaceMode('favourites');
        }
        setActiveTab(tab);
      }}
      profile={profile}
      activeStudySpot={activeStudySpot}
      isDemoMode={isDemoMode}
      onSignOut={handleSignOut}
      onOpenAuth={() => setIsDemoMode(false)}
    >
      {activeTab === 'home' ? (
        <HomeDashboard
          profile={profile}
          sessions={sessions}
          nearbyCount={ISLAMABAD_STUDY_PLACES.length}
          activeStudySpot={activeStudySpot}
          isDemoMode={isDemoMode}
          onJumpToTimer={(presetMins) => {
            if (presetMins) setTimerPresetMins(presetMins);
            setActiveTab('timer');
          }}
          onOpenPlaces={() => setActiveTab('places')}
          onAcceptChallenge={handleAcceptChallenge}
          onOpenAuth={() => setIsDemoMode(false)}
          onSignOut={handleSignOut}
        />
      ) : null}

      {activeTab === 'timer' ? (
        <FocusTimer
          xp={profile.xp}
          activeStudySpot={activeStudySpot}
          allSpots={ISLAMABAD_STUDY_PLACES}
          initialDurationMins={timerPresetMins}
          challengeAccepted={profile.challengeAccepted && !profile.challengeCompleted}
          onSelectStudySpot={(spot) => setActiveStudySpot(spot)}
          onCompleteSession={handleCompleteSession}
          onAbandonSession={handleAbandonSession}
        />
      ) : null}

      {activeTab === 'places' ? (
        <NearbyStudyPlaces
          places={ISLAMABAD_STUDY_PLACES}
          favouriteIds={favourites.map((f) => f.placeId)}
          onSelectPlace={(place, distanceKm) => {
            setSelectedPlace(place);
            setSelectedPlaceDistanceKm(distanceKm);
            setPlaceMode('details');
            setActiveTab('favourites');
          }}
        />
      ) : null}

      {activeTab === 'favourites' ? (
        <PlaceDetailsFavourites
          mode={placeMode}
          onModeChange={setPlaceMode}
          selectedPlace={selectedPlace}
          distanceKm={selectedPlaceDistanceKm}
          allPlaces={ISLAMABAD_STUDY_PLACES}
          favourites={favourites}
          reviews={combinedReviews}
          userEmail={profile.email}
          currentUserId={firebaseUser?.uid || profile.uid}
          activeStudySpotId={activeStudySpot.id}
          onBackToPlaces={() => setActiveTab('places')}
          onSelectPlaceFromFavs={(place) => {
            setSelectedPlace(place);
            setSelectedPlaceDistanceKm(place.defaultDistanceKm);
            setPlaceMode('details');
          }}
          onToggleFavourite={handleToggleFavourite}
          onSubmitReview={handleSubmitReview}
          onDeleteReview={handleDeleteReview}
          onSetActiveStudySpot={(place) => {
            setActiveStudySpot(place);
            setActiveTab('timer');
          }}
        />
      ) : null}
    </NavigationShell>
  );
}

export default function App() {
  return (
    <ErrorBoundary>
      <AppContent />
    </ErrorBoundary>
  );
}
