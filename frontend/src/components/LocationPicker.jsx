import { useEffect, useState } from 'react';

import { MapContainer, TileLayer, CircleMarker, GeoJSON, Polygon, useMap, useMapEvents } from 'react-leaflet';

import 'leaflet/dist/leaflet.css';

import NearbyPlacesLayer from './NearbyPlacesLayer';

import booleanPointInPolygon from '@turf/boolean-point-in-polygon';
import { point } from '@turf/helpers';

import tamilNaduBoundary from '../Data/tamil-nadu-boundary.json';

import tamilNaduDistricts from '../Data/tamil-nadu-district.json';

const outsideMaskCoordinates = [
  [
    [-90, -180],
    [-90, 180],
    [90, 180],
    [90, -180],
    [-90, -180]
  ],

  ...tamilNaduBoundary.features.flatMap(feature => {
    const geometry = feature.geometry;

    if (geometry.type === 'MultiPolygon') {
      return geometry.coordinates.map(polygon =>
        polygon[0].map(([longitude, latitude]) => [
          latitude,
          longitude
        ])
      );
    }

    if (geometry.type === 'Polygon') {
      return [
        geometry.coordinates[0].map(([longitude, latitude]) => [
          latitude,
          longitude
        ])
      ];
    }

    return [];
  })
];


// Check whether a latitude and longitude are inside Tamil Nadu.
function isInsideTamilNadu(latitude, longitude) {
  if (!tamilNaduBoundary || !tamilNaduBoundary.features) {
    return false;
  }

  const locationPoint = point([longitude, latitude]);

 

  return tamilNaduBoundary.features.some(feature =>
    booleanPointInPolygon(locationPoint, feature)
  );
}

function detectTamilNaduDistrict(latitude, longitude) {
  if (
    !tamilNaduDistricts ||
    !tamilNaduDistricts.features
  ) {
    return '';
  }

  const locationPoint = point([longitude, latitude]);

  const matchingDistrict = tamilNaduDistricts.features.find(
    feature =>
      booleanPointInPolygon(locationPoint, feature)
  );

  if (!matchingDistrict) {
    return '';
  }

  return matchingDistrict.properties.dtname || '';
}



// Automatically move the map to a searched location.
function MapController({ searchPosition }) {
  const map = useMap();

  useEffect(() => {
    if (searchPosition) {
      map.flyTo(searchPosition, 16, {
        duration: 1.2
      });
    }
  }, [searchPosition, map]);

  return null;
}


// Detect clicks on the map.
function MapClickHandler({ onLocationSelect }) {
  useMapEvents({
    click(event) {
      onLocationSelect(
        event.latlng.lat,
        event.latlng.lng
      );
    }
  });

  return null;
}


export default function LocationPicker({ onLocationSelect }) {
  const [searchText, setSearchText] = useState('');
  const [suggestions, setSuggestions] = useState([]);
  const [selectedPosition, setSelectedPosition] = useState(null);
  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState('');
  const [searchPosition, setSearchPosition] = useState(null);
  const [livePosition, setLivePosition] = useState(null);
const [locationLoading, setLocationLoading] = useState(true);

// Detect the donor's current live GPS location when the map opens.
useEffect(() => {
  if (!navigator.geolocation) {
    setMessage('Your browser does not support live location.');
    setLocationLoading(false);
    return;
  }

  navigator.geolocation.getCurrentPosition(
    position => {
      const latitude = position.coords.latitude;
      const longitude = position.coords.longitude;

      if (!isInsideTamilNadu(latitude, longitude)) {
        setMessage(
          'Your current location is outside Tamil Nadu. Please select a location inside Tamil Nadu.'
        );
        setLocationLoading(false);
        return;
      }

      const currentPosition = [latitude, longitude];

      setLivePosition(currentPosition);
      setSelectedPosition(currentPosition);
      setSearchPosition(currentPosition);

      setLocationLoading(false);
    },
    error => {
      setMessage(
        'Live location permission was denied or unavailable. You can select a location manually on the map.'
      );
      setLocationLoading(false);
    },
    {
      enableHighAccuracy: true,
      timeout: 15000,
      maximumAge: 0
    }
  );
}, []);


  // Search for locations and keep only results inside Tamil Nadu.
  useEffect(() => {
    if (searchText.trim().length < 2) {
      setSuggestions([]);
      return;
    }

    let cancelled = false;

    const timer = setTimeout(async () => {
      try {
        setLoading(true);
        setMessage('');

        const url =
          `https://photon.komoot.io/api/?q=${encodeURIComponent(searchText)}` +
          '&limit=6&countrycode=in&lat=11.94&lon=79.80';

        const response = await fetch(url);

        if (!response.ok) {
          throw new Error('Location search failed.');
        }

        const data = await response.json();

        const results = (data.features || []).filter(feature => {
          const [longitude, latitude] = feature.geometry.coordinates;

          return isInsideTamilNadu(latitude, longitude);
        });

        if (!cancelled) {
          setSuggestions(results);
        }

      } catch (error) {
        if (!cancelled) {
          setSuggestions([]);
          setMessage('Could not search locations. Please try again.');
        }

      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    }, 700);

    return () => {
      cancelled = true;
      clearTimeout(timer);
    };

  }, [searchText]);


  // Select a searched location.
  async function selectPlace(feature) {
    const [longitude, latitude] = feature.geometry.coordinates;

    // Reject locations outside Tamil Nadu.
    if (!isInsideTamilNadu(latitude, longitude)) {
      setMessage(
        'This location is outside Tamil Nadu. Please select a location inside Tamil Nadu.'
      );
      return;
    }

    const position = [latitude, longitude];

    setSelectedPosition(position);
    setSearchPosition(position);

    setSearchText(
      feature.properties.name || feature.properties.city || ''
    );

    setSuggestions([]);

    setMessage('Getting the selected address...');

    await updateAddress(latitude, longitude);
  }


  // Retrieve the address of the selected coordinates.
  async function updateAddress(latitude, longitude) {
    try {
      const response = await fetch(
        `https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=${latitude}&lon=${longitude}&addressdetails=1`
      );

      if (!response.ok) {
        throw new Error('Could not retrieve the address.');
      }

      const data = await response.json();
const address = data.address || {};

// Detect the district using the actual GeoJSON boundary.
const district = detectTamilNaduDistrict(
  latitude,
  longitude
);

if (!district) {
  setMessage(
    'Could not detect the district for this location. Please select another pickup point.'
  );
  return;
}

      onLocationSelect({
        latitude,
        longitude,
        city: district.replace(/\s+District$/i, ''),
        pickupAddress: data.display_name || ''
      });

      setMessage(
        'Location selected. Please verify the pickup address.'
      );

    } catch (error) {
      setMessage(error.message);
    }
  }


  // Handle a direct click on the map.
  function handleMapClick(latitude, longitude) {

    // Reject map clicks outside Tamil Nadu.
    if (!isInsideTamilNadu(latitude, longitude)) {
      setMessage(
        'Please select a pickup location inside Tamil Nadu.'
      );
      return;
    }

    setSelectedPosition([latitude, longitude]);

    setMessage('Getting the selected address...');

    updateAddress(latitude, longitude);
  }


  return (
    <div className="location-picker">

      <label className="location-search">
        Search your pickup location

        <input
          type="text"
          value={searchText}
          onChange={event => {
            setSearchText(event.target.value);
            setMessage('');
          }}
          placeholder="Search city, street, landmark or area..."
          autoComplete="off"
        />
      </label>


      {loading && (
        <p className="muted">
          Searching locations...
        </p>
      )}


      {suggestions.length > 0 && (
        <div className="location-suggestions">

          {suggestions.map((feature, index) => {
            const place = feature.properties || {};

            return (
              <button
                type="button"
                key={`${place.osm_id || place.name || 'place'}-${index}`}
                onClick={() => selectPlace(feature)}
                className="location-suggestion"
              >
                <strong>
                  {place.name || place.city || 'Unnamed place'}
                </strong>

                <span>
                  {[
                    place.street,
                    place.city,
                    place.county,
                    place.state
                  ].filter(Boolean).join(', ')}
                </span>
              </button>
            );
          })}

        </div>
      )}


      {searchText.trim().length >= 2 &&
        !loading &&
        suggestions.length === 0 &&
        !message && (
          <p className="muted">
            No matching Tamil Nadu locations found.
          </p>
        )}


      <MapContainer
        center={[11.94, 79.80]}
        zoom={7}
        style={{ height: '400px', width: '100%' }}
        scrollWheelZoom={true}
      >

        {/* Satellite map */}
        <TileLayer
          attribution='Tiles &copy; Esri'
          url="https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"
          maxNativeZoom={18}
          maxZoom={19}
        />


        {/* Place names, cities and boundaries */}
        <TileLayer
          attribution='Labels &copy; Esri, HERE, Garmin'
          url="https://services.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/{z}/{y}/{x}"
          maxZoom={19}
        />


        {/* Roads and transportation labels */}
        <TileLayer
          attribution='Transportation &copy; Esri'
          url="https://services.arcgisonline.com/ArcGIS/rest/services/Reference/World_Transportation/MapServer/tile/{z}/{y}/{x}"
          maxZoom={19}
        />


        <MapController searchPosition={searchPosition} />

{/* Shade the area outside Tamil Nadu */}
<Polygon
  positions={outsideMaskCoordinates}
  pathOptions={{
    color: 'transparent',
    weight: 0,
    fillColor: '#555555',
    fillOpacity: 0.65,
    fillRule: 'evenodd',
    interactive: false
  }}
/>

{/* Display the actual Tamil Nadu boundary */}
<GeoJSON
  data={tamilNaduBoundary}
  style={{
    color: '#ff3333',
    weight: 3,
    opacity: 1,
    fillColor: '#ff3333',
    fillOpacity: 0.05
  }}
/>

<NearbyPlacesLayer />

        <MapClickHandler
          onLocationSelect={handleMapClick}
        />

{/* Blue marker for the donor's current live GPS location */}
{livePosition && (
  <CircleMarker
    center={livePosition}
    radius={12}
    pathOptions={{
      color: '#ffffff',
      weight: 3,
      fillColor: '#2196f3',
      fillOpacity: 0.9
    }}
  />
)}
        {/* Red marker for the selected pickup location */}
        {selectedPosition && (
          <CircleMarker
            center={selectedPosition}
            radius={6}
            pathOptions={{
              color: '#ffffff',
              weight: 2,
              fillColor: '#e53935',
              fillOpacity: 1
            }}
          />
        )}

      </MapContainer>


      {message && (
        <p className="muted">
          {message}
        </p>
      )}


      <p className="muted">
        Select a search result, then click the map to adjust
        the exact pickup point.
      </p>

    </div>
  );
}