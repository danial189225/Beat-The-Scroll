import { useMemo, useState } from 'react';
import {
  DEFAULT_ISB_COORDS,
  ISLAMABAD_MAP_IMAGE,
  haversineKm,
} from '../data/studyPlaces';
import type { PlaceCategory, PlacesViewState, StudyPlace } from '../types';
import { SafeImage } from './SafeImage';

interface NearbyStudyPlacesProps {
  places: StudyPlace[];
  favouriteIds: string[];
  onSelectPlace: (place: StudyPlace, distanceKm: number) => void;
}

const CATEGORIES: { id: 'all' | PlaceCategory; label: string }[] = [
  { id: 'all', label: 'All' },
  { id: 'library', label: 'Libraries' },
  { id: 'centre', label: 'Study Centres' },
  { id: 'cafe', label: 'Cafés' },
];

const VIEW_STATES: { id: PlacesViewState; label: string }[] = [
  { id: 'normal', label: 'Live' },
  { id: 'loading', label: 'Loading' },
  { id: 'gps-off', label: 'Location Off' },
  { id: 'offline', label: 'Offline' },
  { id: 'empty', label: 'Empty' },
];

export function NearbyStudyPlaces({
  places,
  favouriteIds,
  onSelectPlace,
}: NearbyStudyPlacesProps) {
  const [searchQuery, setSearchQuery] = useState('');
  const [activeCategory, setActiveCategory] = useState<'all' | PlaceCategory>('all');
  const [viewState, setViewState] = useState<PlacesViewState>('normal');
  const [userCoords, setUserCoords] = useState<{ lat: number; lng: number } | null>(null);
  const [gpsStatusLabel, setGpsStatusLabel] = useState('H-12');
  const [selectedMapPinId, setSelectedMapPinId] = useState<string>(places[0]?.id || '');

  function requestRealLocation() {
    if (!navigator.geolocation) {
      setViewState('gps-off');
      return;
    }
    setViewState('loading');
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setUserCoords({ lat: pos.coords.latitude, lng: pos.coords.longitude });
        setGpsStatusLabel('GPS Live');
        setViewState('normal');
      },
      () => {
        setUserCoords(null);
        setGpsStatusLabel('H-12');
        setViewState('gps-off');
      },
      { timeout: 6000 },
    );
  }

  const placesWithDistances = useMemo(() => {
    const origin = userCoords || DEFAULT_ISB_COORDS;
    return places
      .map((place) => ({
        place,
        distanceKm: userCoords
          ? haversineKm(origin.lat, origin.lng, place.lat, place.lng)
          : place.defaultDistanceKm,
      }))
      .sort((a, b) => a.distanceKm - b.distanceKm);
  }, [places, userCoords]);

  const filteredPlaces = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return placesWithDistances.filter(({ place }) => {
      const catMatch = activeCategory === 'all' || place.category === activeCategory;
      const textMatch =
        !q ||
        place.name.toLowerCase().includes(q) ||
        place.sector.toLowerCase().includes(q) ||
        place.amenities.toLowerCase().includes(q) ||
        place.categoryLabel.toLowerCase().includes(q);
      return catMatch && textMatch;
    });
  }, [placesWithDistances, activeCategory, searchQuery]);

  const effectiveEmpty = viewState === 'empty' || (viewState === 'normal' && filteredPlaces.length === 0);

  return (
    <div className="flex flex-col gap-5">
      {/* Header */}
      <header className="flex items-center justify-between gap-3">
        <div>
          <h1 className="font-headline text-2xl font-bold text-dark-on-surface">Study Spots</h1>
          <p className="font-body text-xs sm:text-sm text-dark-on-surface-variant">
            Islamabad · Sorted by Haversine distance
          </p>
        </div>

        <button
          type="button"
          onClick={requestRealLocation}
          className="min-h-[44px] inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-dark-surface-container border border-dark-outline-variant font-mono text-xs font-medium text-dark-tertiary hover:bg-dark-surface-container-high transition-colors whitespace-nowrap"
          title="Use current GPS coordinates for Haversine sorting"
        >
          <span className="material-symbols-outlined text-base" aria-hidden="true">
            my_location
          </span>
          <span>{gpsStatusLabel}</span>
        </button>
      </header>

      {/* Search & Filter Row */}
      <div className="flex flex-col gap-3">
        <label className="flex flex-col w-full">
          <span className="sr-only">Search study spots in Islamabad</span>
          <div className="relative flex items-center">
            <span
              className="material-symbols-outlined absolute left-3.5 text-dark-on-surface-variant pointer-events-none text-lg"
              aria-hidden="true"
            >
              search
            </span>
            <input
              type="search"
              value={searchQuery}
              onChange={(e) => {
                setSearchQuery(e.target.value);
                if (viewState !== 'normal') setViewState('normal');
              }}
              placeholder="Search libraries, F-6 cafés, quiet halls..."
              className="w-full min-h-[48px] pl-11 pr-4 rounded-xl bg-dark-surface-container-low border border-dark-outline-variant text-dark-on-surface placeholder-dark-outline font-body text-sm focus:border-dark-primary focus:ring-1 focus:ring-dark-primary focus:outline-none"
            />
          </div>
        </label>

        {/* Category Filter Tabs + State Switcher */}
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2.5">
          <div
            className="flex items-center gap-2 overflow-x-auto py-0.5"
            role="group"
            aria-label="Study spot categories"
          >
            {CATEGORIES.map((cat) => {
              const active = activeCategory === cat.id;
              return (
                <button
                  key={cat.id}
                  type="button"
                  onClick={() => {
                    setActiveCategory(cat.id);
                    setViewState('normal');
                  }}
                  aria-pressed={active}
                  className={`shrink-0 min-h-[44px] px-4 rounded-xl border font-label text-xs font-semibold transition-colors whitespace-nowrap ${
                    active
                      ? 'bg-dark-primary-container text-dark-on-primary-container border-dark-primary'
                      : 'bg-dark-surface-container-low text-dark-on-surface-variant border-dark-outline-variant hover:text-dark-on-surface'
                  }`}
                >
                  {cat.label}
                </button>
              );
            })}
          </div>

          <div className="flex items-center gap-1.5 overflow-x-auto py-0.5">
            <span className="font-label text-xs text-dark-outline shrink-0 mr-1">View:</span>
            {VIEW_STATES.map((st) => {
              const active = viewState === st.id;
              return (
                <button
                  key={st.id}
                  type="button"
                  onClick={() => setViewState(st.id)}
                  className={`min-h-[36px] px-2.5 rounded-lg font-label text-xs font-medium shrink-0 transition-colors whitespace-nowrap ${
                    active
                      ? 'bg-dark-surface-container text-dark-primary border border-dark-outline-variant'
                      : 'bg-dark-surface-container-low text-dark-on-surface-variant hover:text-dark-on-surface'
                  }`}
                >
                  {st.label}
                </button>
              );
            })}
          </div>
        </div>
      </div>

      {/* State Panels */}
      {viewState === 'loading' ? (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          {[1, 2, 3, 4].map((idx) => (
            <div
              key={idx}
              className="p-5 rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant animate-pulse flex flex-col gap-3"
            >
              <div className="h-4 w-2/3 rounded bg-dark-surface-container-high" />
              <div className="h-3 w-1/2 rounded bg-dark-surface-container-high" />
              <div className="h-3 w-3/4 rounded bg-dark-surface-container-high" />
            </div>
          ))}
        </div>
      ) : null}

      {viewState === 'gps-off' ? (
        <div className="p-8 rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant flex flex-col items-center text-center gap-4">
          <span className="material-symbols-outlined text-dark-amber text-4xl" aria-hidden="true">
            location_off
          </span>
          <div>
            <h2 className="font-title text-base font-semibold text-dark-on-surface">
              Location Permission Required
            </h2>
            <p className="font-body text-sm text-dark-on-surface-variant mt-1">
              Enable GPS to calculate Haversine distances to nearby Islamabad study spots.
            </p>
          </div>
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={requestRealLocation}
              className="min-h-[48px] px-5 rounded-xl bg-dark-primary text-dark-on-primary font-label text-sm font-semibold"
            >
              Enable Location
            </button>
            <button
              type="button"
              onClick={() => setViewState('normal')}
              className="min-h-[48px] px-5 rounded-xl bg-dark-surface-container-high border border-dark-outline-variant text-dark-on-surface font-label text-sm font-semibold"
            >
              Use H-12 Default
            </button>
          </div>
        </div>
      ) : null}

      {viewState === 'offline' ? (
        <div className="p-8 rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant flex flex-col items-center text-center gap-4">
          <span className="material-symbols-outlined text-dark-error text-4xl" aria-hidden="true">
            cloud_off
          </span>
          <div>
            <h2 className="font-title text-base font-semibold text-dark-on-surface">
              You&apos;re Offline
            </h2>
            <p className="font-body text-sm text-dark-on-surface-variant mt-1">
              Could not reach study places directory. Check your connection and retry.
            </p>
          </div>
          <button
            type="button"
            onClick={() => setViewState('normal')}
            className="min-h-[48px] px-6 rounded-xl bg-dark-surface-container-high border border-dark-outline-variant text-dark-on-surface font-label text-sm font-semibold"
          >
            Retry Connection
          </button>
        </div>
      ) : null}

      {effectiveEmpty ? (
        <div className="p-8 rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant flex flex-col items-center text-center gap-3">
          <span className="material-symbols-outlined text-dark-outline text-4xl" aria-hidden="true">
            search_off
          </span>
          <div>
            <h2 className="font-title text-base font-semibold text-dark-on-surface">
              No Matching Study Spots
            </h2>
            <p className="font-body text-sm text-dark-on-surface-variant mt-1">
              Try clearing your search or switching back to All categories.
            </p>
          </div>
          <button
            type="button"
            onClick={() => {
              setSearchQuery('');
              setActiveCategory('all');
              setViewState('normal');
            }}
            className="min-h-[44px] px-5 rounded-xl bg-dark-primary-container text-dark-on-primary-container font-label text-sm font-semibold"
          >
            Reset Filters
          </button>
        </div>
      ) : null}

      {/* Normal View: Map + Proximity List */}
      {viewState === 'normal' && !effectiveEmpty ? (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
          {/* Interactive Map View */}
          <section
            aria-label="Islamabad study spots map"
            className="lg:col-span-5 relative rounded-2xl overflow-hidden border border-dark-outline-variant h-52 lg:h-[420px] bg-dark-surface-container-low"
          >
            <SafeImage
              src={ISLAMABAD_MAP_IMAGE}
              alt="Map of Islamabad study spots across sectors H-12, H-9, and F-6"
              className="w-full h-full object-cover"
              fallbackIcon="map"
              fallbackLabel="Islamabad Sector Grid"
            />
            <div className="absolute inset-0 bg-gradient-to-t from-black/50 via-transparent to-black/20 pointer-events-none" />

            {/* Interactive Map Pins */}
            {filteredPlaces.map(({ place, distanceKm }) => {
              const isSelected = selectedMapPinId === place.id;
              const iconName =
                place.category === 'library'
                  ? 'local_library'
                  : place.category === 'centre'
                    ? 'menu_book'
                    : 'local_cafe';
              return (
                <button
                  key={place.id}
                  type="button"
                  onClick={() => {
                    setSelectedMapPinId(place.id);
                    onSelectPlace(place, distanceKm);
                  }}
                  style={{ top: place.pinPosition.top, left: place.pinPosition.left }}
                  className={`absolute -translate-x-1/2 -translate-y-1/2 inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-xl font-mono text-xs font-semibold shadow-lg transition-transform hover:scale-105 whitespace-nowrap ${
                    isSelected
                      ? 'bg-dark-primary text-dark-on-primary'
                      : 'bg-dark-surface-container-highest/95 text-dark-on-surface border border-dark-outline'
                  }`}
                >
                  <span
                    className="material-symbols-outlined text-sm"
                    style={isSelected ? { fontVariationSettings: "'FILL' 1" } : undefined}
                    aria-hidden="true"
                  >
                    {iconName}
                  </span>
                  <span className="tabular-nums">{distanceKm.toFixed(1)} km</span>
                </button>
              );
            })}
          </section>

          {/* Proximity-Sorted Study Places List */}
          <section aria-label="Nearby study spots list" className="lg:col-span-7 flex flex-col gap-3">
            {filteredPlaces.map(({ place, distanceKm }) => {
              const saved = favouriteIds.includes(place.id);
              return (
                <button
                  key={place.id}
                  type="button"
                  onClick={() => onSelectPlace(place, distanceKm)}
                  onMouseEnter={() => setSelectedMapPinId(place.id)}
                  className="w-full text-left p-4 sm:p-5 rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant flex flex-col gap-2.5 hover:bg-dark-surface-container transition-colors"
                >
                  <header className="flex items-start justify-between gap-3">
                    <div className="min-w-0">
                      <div className="flex items-center gap-2">
                        <h2 className="font-title text-base font-semibold text-dark-on-surface truncate">
                          {place.name}
                        </h2>
                        {saved ? (
                          <span
                            className="material-symbols-outlined text-dark-primary text-base shrink-0"
                            style={{ fontVariationSettings: "'FILL' 1" }}
                            aria-label="Saved to favourites"
                          >
                            bookmark
                          </span>
                        ) : null}
                      </div>
                      <p className="font-body text-xs text-dark-on-surface-variant mt-0.5">
                        {place.sector} · {place.categoryLabel}
                      </p>
                    </div>
                    <span className="font-mono text-xs font-semibold text-dark-primary tabular-nums shrink-0">
                      {distanceKm.toFixed(1)} km away
                    </span>
                  </header>

                  <div className="flex items-center justify-between gap-2 flex-wrap text-xs">
                    <div className="flex items-center gap-3 text-dark-on-surface-variant">
                      <span className="inline-flex items-center gap-1 font-mono font-semibold text-dark-amber tabular-nums">
                        <span
                          className="material-symbols-outlined text-sm"
                          style={{ fontVariationSettings: "'FILL' 1" }}
                          aria-hidden="true"
                        >
                          star
                        </span>
                        {place.rating.toFixed(1)}
                      </span>
                      <span className="font-body">{place.amenities}</span>
                    </div>
                    <span className="font-label font-medium text-dark-tertiary">
                      {place.openUntil}
                    </span>
                  </div>
                </button>
              );
            })}
          </section>
        </div>
      ) : null}
    </div>
  );
}
