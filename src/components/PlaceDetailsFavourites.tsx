import { useState, type FormEvent } from 'react';
import {
  MAX_REVIEW_LEN,
  MIN_REVIEW_LEN,
  type FavouritePlace,
  type PlaceReview,
  type StudyPlace,
} from '../types';
import { SafeImage } from './SafeImage';

interface PlaceDetailsFavouritesProps {
  mode: 'details' | 'favourites';
  onModeChange: (mode: 'details' | 'favourites') => void;
  selectedPlace: StudyPlace;
  distanceKm: number;
  allPlaces: StudyPlace[];
  favourites: FavouritePlace[];
  reviews: PlaceReview[];
  userEmail: string;
  currentUserId: string;
  activeStudySpotId: string;
  onBackToPlaces: () => void;
  onSelectPlaceFromFavs: (place: StudyPlace) => void;
  onToggleFavourite: (place: StudyPlace, distanceKm: number) => void;
  onSubmitReview: (placeId: string, rating: number, comment: string) => Promise<void>;
  onDeleteReview: (placeId: string, reviewId: string) => Promise<void>;
  onSetActiveStudySpot: (place: StudyPlace) => void;
}

export function PlaceDetailsFavourites({
  mode,
  onModeChange,
  selectedPlace,
  distanceKm,
  allPlaces,
  favourites,
  reviews,
  userEmail,
  currentUserId,
  activeStudySpotId,
  onBackToPlaces,
  onSelectPlaceFromFavs,
  onToggleFavourite,
  onSubmitReview,
  onDeleteReview,
  onSetActiveStudySpot,
}: PlaceDetailsFavouritesProps) {
  const [selectedStars, setSelectedStars] = useState(4);
  const [reviewText, setReviewText] = useState('');
  const [reviewError, setReviewError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const isSaved = favourites.some((f) => f.placeId === selectedPlace.id);
  const isActiveTimerSpot = activeStudySpotId === selectedPlace.id;

  async function handleReviewSubmit(e: FormEvent) {
    e.preventDefault();
    const trimmed = reviewText.trim();
    if (trimmed.length < MIN_REVIEW_LEN) {
      setReviewError(`Please write at least ${MIN_REVIEW_LEN} characters before posting.`);
      return;
    }
    setReviewError('');
    setSubmitting(true);
    try {
      await onSubmitReview(selectedPlace.id, selectedStars, trimmed.slice(0, MAX_REVIEW_LEN));
      setReviewText('');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="flex flex-col gap-5">
      {/* Top Contextual Bar + Mode Switcher */}
      <header className="flex flex-col gap-3">
        <div className="flex items-center justify-between gap-3">
          <button
            type="button"
            onClick={onBackToPlaces}
            aria-label="Back to Nearby Study Places"
            className="min-w-[48px] min-h-[48px] inline-flex items-center justify-center rounded-full bg-dark-surface-container-low border border-dark-outline-variant text-dark-on-surface hover:bg-dark-surface-container transition-colors"
          >
            <span className="material-symbols-outlined" aria-hidden="true">
              arrow_back
            </span>
          </button>

          <h1 className="font-headline text-xl font-bold text-dark-on-surface truncate">
            Spot Details &amp; Saved
          </h1>

          <button
            type="button"
            onClick={() => onToggleFavourite(selectedPlace, distanceKm)}
            aria-label={isSaved ? 'Remove from Favourites' : 'Save to Favourites'}
            aria-pressed={isSaved}
            className={`min-w-[48px] min-h-[48px] inline-flex items-center justify-center rounded-full border transition-colors ${
              isSaved
                ? 'bg-dark-primary-container text-dark-on-primary-container border-dark-primary'
                : 'bg-dark-surface-container-low text-dark-on-surface border-dark-outline-variant hover:bg-dark-surface-container'
            }`}
          >
            <span
              className="material-symbols-outlined"
              style={isSaved ? { fontVariationSettings: "'FILL' 1" } : undefined}
              aria-hidden="true"
            >
              bookmark
            </span>
          </button>
        </div>

        {/* Segmented View Switcher: Details & Reviews vs. My Favourites */}
        <div
          className="grid grid-cols-2 gap-1 p-1 rounded-xl bg-dark-surface-container-low border border-dark-outline-variant"
          role="tablist"
        >
          <button
            type="button"
            role="tab"
            aria-selected={mode === 'details'}
            onClick={() => onModeChange('details')}
            className={`min-h-[48px] rounded-lg font-label text-xs sm:text-sm font-semibold transition-colors whitespace-nowrap ${
              mode === 'details'
                ? 'bg-dark-primary-container text-dark-on-primary-container'
                : 'bg-transparent text-dark-on-surface-variant hover:text-dark-on-surface'
            }`}
          >
            Details &amp; Reviews
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={mode === 'favourites'}
            onClick={() => onModeChange('favourites')}
            className={`min-h-[48px] rounded-lg font-label text-xs sm:text-sm font-semibold transition-colors whitespace-nowrap ${
              mode === 'favourites'
                ? 'bg-dark-primary-container text-dark-on-primary-container'
                : 'bg-transparent text-dark-on-surface-variant hover:text-dark-on-surface'
            }`}
          >
            My Favourites ({favourites.length})
          </button>
        </div>
      </header>

      {/* View 1: Place Details & Reviews */}
      {mode === 'details' ? (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
          {/* Left Column: Place Banner & Write Review */}
          <div className="lg:col-span-7 flex flex-col gap-5">
            {/* Place Banner Photo Card */}
            <section
              aria-label="Place photo and summary"
              className="rounded-2xl overflow-hidden bg-dark-surface-container-low border border-dark-outline-variant"
            >
              <SafeImage
                src={selectedPlace.imageUrl}
                alt={`${selectedPlace.name} study hall`}
                className="w-full h-48 sm:h-56 object-cover"
                fallbackIcon="local_library"
                fallbackLabel={selectedPlace.name}
              />
              <div className="p-5 flex flex-col gap-3">
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <h2 className="font-headline text-xl font-bold text-dark-on-surface">
                      {selectedPlace.name}
                    </h2>
                    <p className="font-body text-xs sm:text-sm text-dark-on-surface-variant mt-0.5">
                      {selectedPlace.sector} · {selectedPlace.openUntil}
                    </p>
                  </div>
                  <span className="font-mono text-xs font-semibold text-dark-primary tabular-nums shrink-0">
                    {distanceKm.toFixed(1)} km away
                  </span>
                </div>

                <p className="font-body text-xs text-dark-on-surface-variant">
                  {selectedPlace.amenities}
                </p>

                {/* Rating Summary & Actions */}
                <div className="flex items-center justify-between gap-3 flex-wrap pt-1">
                  <div className="inline-flex items-center gap-1.5">
                    <span
                      className="material-symbols-outlined text-dark-amber text-lg"
                      style={{ fontVariationSettings: "'FILL' 1" }}
                      aria-hidden="true"
                    >
                      star
                    </span>
                    <span className="font-mono text-sm font-semibold text-dark-on-surface tabular-nums">
                      {selectedPlace.rating.toFixed(1)}
                    </span>
                    <span className="font-body text-xs text-dark-on-surface-variant">
                      ({selectedPlace.reviewCount + reviews.length} student reviews)
                    </span>
                  </div>

                  <div className="flex items-center gap-2">
                    <button
                      type="button"
                      onClick={() => onToggleFavourite(selectedPlace, distanceKm)}
                      className={`min-h-[44px] px-3.5 rounded-xl border font-label text-xs font-semibold inline-flex items-center gap-1.5 transition-colors whitespace-nowrap ${
                        isSaved
                          ? 'bg-dark-surface-container text-dark-primary border-dark-primary/50'
                          : 'bg-dark-surface-container text-dark-on-surface border-dark-outline-variant hover:bg-dark-surface-container-high'
                      }`}
                    >
                      <span
                        className="material-symbols-outlined text-base"
                        style={isSaved ? { fontVariationSettings: "'FILL' 1" } : undefined}
                        aria-hidden="true"
                      >
                        {isSaved ? 'bookmark_added' : 'bookmark_add'}
                      </span>
                      <span>{isSaved ? 'Saved' : 'Save'}</span>
                    </button>

                    <button
                      type="button"
                      onClick={() => onSetActiveStudySpot(selectedPlace)}
                      className="min-h-[44px] px-3.5 rounded-xl bg-dark-primary text-dark-on-primary font-label text-xs font-semibold inline-flex items-center gap-1.5 hover:opacity-90 transition-opacity whitespace-nowrap"
                    >
                      <span className="material-symbols-outlined text-base" aria-hidden="true">
                        timer
                      </span>
                      <span>{isActiveTimerSpot ? 'Studying Here' : 'Study Here (+20% XP)'}</span>
                    </button>
                  </div>
                </div>
              </div>
            </section>

            {/* Interactive Review Form */}
            <section
              aria-label="Write a review"
              className="p-5 rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant flex flex-col gap-4"
            >
              <h3 className="font-title text-base font-semibold text-dark-on-surface">
                Rate &amp; Review This Spot
              </h3>

              {/* Star Rating Selector */}
              <div className="flex items-center gap-1" role="group" aria-label="Star rating">
                {[1, 2, 3, 4, 5].map((star) => {
                  const filled = star <= selectedStars;
                  return (
                    <button
                      key={star}
                      type="button"
                      onClick={() => setSelectedStars(star)}
                      aria-label={`${star} star${star > 1 ? 's' : ''}`}
                      className={`min-w-[44px] min-h-[44px] inline-flex items-center justify-center rounded-lg hover:bg-dark-surface-container transition-colors ${
                        filled ? 'text-dark-amber' : 'text-dark-outline'
                      }`}
                    >
                      <span
                        className="material-symbols-outlined text-2xl"
                        style={filled ? { fontVariationSettings: "'FILL' 1" } : undefined}
                        aria-hidden="true"
                      >
                        star
                      </span>
                    </button>
                  );
                })}
              </div>

              <form onSubmit={handleReviewSubmit} noValidate className="flex flex-col gap-3">
                <label className="flex flex-col gap-1.5">
                  <span className="font-label text-xs font-semibold text-dark-on-surface-variant">
                    Your Review (Required)
                  </span>
                  <textarea
                    rows={3}
                    maxLength={MAX_REVIEW_LEN}
                    value={reviewText}
                    onChange={(e) => {
                      setReviewText(e.target.value);
                      if (reviewError && e.target.value.trim().length >= MIN_REVIEW_LEN) {
                        setReviewError('');
                      }
                    }}
                    placeholder="Share Wi-Fi speed, outlet availability, and noise level..."
                    className="p-3.5 rounded-xl bg-dark-surface-container border border-dark-outline-variant text-dark-on-surface placeholder-dark-outline font-body text-sm focus:border-dark-primary focus:ring-1 focus:ring-dark-primary focus:outline-none"
                  />
                  {reviewError ? (
                    <span role="alert" className="font-body text-xs text-dark-error">
                      {reviewError}
                    </span>
                  ) : null}
                </label>

                <button
                  type="submit"
                  disabled={submitting}
                  className="w-full min-h-[48px] px-4 rounded-xl bg-dark-primary text-dark-on-primary font-label text-sm font-semibold hover:opacity-90 transition-opacity disabled:opacity-60"
                >
                  {submitting ? 'Posting...' : 'Post Review'}
                </button>
              </form>
            </section>
          </div>

          {/* Right Column: Student Reviews List */}
          <section aria-label="Student reviews" className="lg:col-span-5 flex flex-col gap-3">
            <h3 className="font-title text-base font-semibold text-dark-on-surface">
              Student Reviews
            </h3>
            {reviews.length === 0 ? (
              <div className="p-5 rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant">
                <p className="font-body text-sm text-dark-on-surface-variant">
                  No student reviews yet for {selectedPlace.name}. Be the first to review!
                </p>
              </div>
            ) : (
              <div className="flex flex-col gap-3">
                {reviews.map((rev) => (
                  <article
                    key={rev.id}
                    className="p-4 rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant flex flex-col gap-2"
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-label text-xs font-semibold text-dark-on-surface truncate">
                        {rev.authorName}
                      </span>
                      <div className="flex items-center gap-2 shrink-0">
                        <span className="font-mono text-xs font-semibold text-dark-amber tabular-nums">
                          {rev.rating.toFixed(1)} ★
                        </span>
                        {rev.authorUid === currentUserId ? (
                          <button
                            type="button"
                            onClick={() => onDeleteReview(selectedPlace.id, rev.id)}
                            aria-label="Delete your review"
                            className="text-dark-outline hover:text-dark-error transition-colors"
                          >
                            <span className="material-symbols-outlined text-base" aria-hidden="true">
                              delete
                            </span>
                          </button>
                        ) : null}
                      </div>
                    </div>
                    <p className="font-body text-sm text-dark-on-surface-variant leading-relaxed">
                      {rev.comment}
                    </p>
                  </article>
                ))}
              </div>
            )}
          </section>
        </div>
      ) : (
        /* View 2: Dedicated Favourites View */
        <div className="flex flex-col gap-4">
          <div className="flex items-center justify-between gap-3">
            <p className="font-body text-xs sm:text-sm text-dark-on-surface-variant truncate">
              Synced to {userEmail}
            </p>
            <span className="font-mono text-xs font-semibold text-dark-primary tabular-nums shrink-0">
              {favourites.length} Saved
            </span>
          </div>

          {favourites.length === 0 ? (
            <div className="p-8 rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant flex flex-col items-center text-center gap-3">
              <span className="material-symbols-outlined text-dark-outline text-4xl" aria-hidden="true">
                bookmark_border
              </span>
              <div>
                <h2 className="font-title text-base font-semibold text-dark-on-surface">
                  No Saved Study Spots Yet
                </h2>
                <p className="font-body text-sm text-dark-on-surface-variant mt-1">
                  Bookmark libraries and quiet cafés from Study Spots to access them quickly.
                </p>
              </div>
              <button
                type="button"
                onClick={onBackToPlaces}
                className="min-h-[44px] px-5 rounded-xl bg-dark-primary text-dark-on-primary font-label text-sm font-semibold"
              >
                Explore Islamabad Spots
              </button>
            </div>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              {favourites.map((fav) => {
                const matchedPlace =
                  allPlaces.find((p) => p.id === fav.placeId) || selectedPlace;
                return (
                  <article
                    key={fav.placeId}
                    className="rounded-2xl overflow-hidden bg-dark-surface-container-low border border-dark-outline-variant flex flex-col"
                  >
                    <SafeImage
                      src={matchedPlace.imageUrl}
                      alt={fav.placeName}
                      className="w-full h-36 object-cover"
                      fallbackIcon="bookmark"
                      fallbackLabel={fav.placeName}
                    />
                    <div className="p-4 flex items-center justify-between gap-3">
                      <div className="min-w-0">
                        <h2 className="font-title text-base font-semibold text-dark-on-surface truncate">
                          {fav.placeName}
                        </h2>
                        <p className="font-body text-xs text-dark-on-surface-variant mt-0.5 tabular-nums">
                          {fav.distanceKm.toFixed(1)} km away · {fav.rating.toFixed(1)} ★ ·{' '}
                          {fav.highlight}
                        </p>
                      </div>
                      <div className="flex items-center gap-2 shrink-0">
                        <button
                          type="button"
                          onClick={() => onSelectPlaceFromFavs(matchedPlace)}
                          className="min-h-[44px] px-3.5 rounded-xl bg-dark-surface-container-high border border-dark-outline-variant text-dark-on-surface font-label text-xs font-semibold hover:bg-dark-surface-bright transition-colors"
                        >
                          Open
                        </button>
                      </div>
                    </div>
                  </article>
                );
              })}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
