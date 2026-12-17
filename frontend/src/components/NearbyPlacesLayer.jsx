import { useEffect, useMemo, useState } from 'react';

import {
  CircleMarker,
  Tooltip,
  useMap,
  useMapEvents
} from 'react-leaflet';
function getPlaceDetails(tags) {
  const type =
    tags.shop ||
    tags.amenity ||
    tags.tourism ||
    tags.leisure ||
    tags.craft ||
    'place';

  const categories = {
    restaurant: { icon: '🍽️', priority: 1, color: '#E87532' },
    cafe: { icon: '☕', priority: 2, color: '#A66B42' },
    fast_food: { icon: '🍔', priority: 2, color: '#E87532' },
    hospital: { icon: '🏥', priority: 1, color: '#D94A4A' },
    clinic: { icon: '🏥', priority: 2, color: '#D94A4A' },
    pharmacy: { icon: '💊', priority: 2, color: '#269B79' },
    school: { icon: '🏫', priority: 2, color: '#527FC5' },
    college: { icon: '🎓', priority: 1, color: '#527FC5' },
    university: { icon: '🎓', priority: 1, color: '#527FC5' },
    fuel: { icon: '⛽', priority: 1, color: '#D58B35' },
    bank: { icon: '🏦', priority: 2, color: '#527FC5' },
    supermarket: { icon: '🛒', priority: 1, color: '#269B79' },
    convenience: { icon: '🛒', priority: 3, color: '#269B79' },
    hotel: { icon: '🏨', priority: 2, color: '#9366C7' },
    bus_station: { icon: '🚌', priority: 1, color: '#527FC5' },
    place_of_worship: { icon: '🛕', priority: 2, color: '#B58A42' },
    attraction: { icon: '📍', priority: 2, color: '#9366C7' }
  };

  if (categories[type]) {
    return {
      type,
      ...categories[type]
    };
  }

  if (tags.shop) {
    return {
      type: 'shop',
      icon: '🛍️',
      priority: 3,
      color: '#269B79'
    };
  }

  return {
    type,
    icon: '📍',
    priority: 4,
    color: '#64748B'
  };
}

function getVisiblePlaces(places, map) {
  const zoom = map.getZoom();

  if (zoom < 14) {
    return {
      markers: [],
      labelIds: new Set()
    };
  }

  const markerLimit =
    zoom >= 18 ? 160 :
    zoom >= 17 ? 120 :
    zoom >= 16 ? 90 :
    zoom >= 15 ? 60 : 35;

  const candidates = places
    .map(place => ({
      ...place,
      point: map.latLngToContainerPoint(place.position)
    }))
    .filter(place =>
      place.point.x >= 0 &&
      place.point.y >= 0 &&
      place.point.x <= map.getSize().x &&
      place.point.y <= map.getSize().y
    )
    .filter(place => zoom >= 15 || place.priority <= 2)
    .sort((a, b) =>
      a.priority - b.priority ||
      a.name.localeCompare(b.name)
    );

  const markers = candidates.slice(0, markerLimit);

  if (zoom < 16) {
    return {
      markers,
      labelIds: new Set()
    };
  }

  const acceptedLabels = [];
  const occupiedAreas = [];

  const labelLimit =
    zoom >= 18 ? 65 :
    zoom >= 17 ? 45 : 28;

  for (const place of markers) {
    if (acceptedLabels.length >= labelLimit) {
      break;
    }

    const width = Math.min(
      210,
      Math.max(75, place.name.length * 6.5 + 30)
    );

    const height = 25;

    const area = {
      left: place.point.x - width / 2,
      right: place.point.x + width / 2,
      top: place.point.y - 38,
      bottom: place.point.y - 38 + height
    };

    const overlaps = occupiedAreas.some(existing =>
      area.left < existing.right + 8 &&
      area.right > existing.left - 8 &&
      area.top < existing.bottom + 5 &&
      area.bottom > existing.top - 5
    );

    if (!overlaps) {
      acceptedLabels.push(place.id);
      occupiedAreas.push(area);
    }
  }

  return {
    markers,
    labelIds: new Set(acceptedLabels)
  };
}

export default function NearbyPlacesLayer() {
  const map = useMap();

  const [places, setPlaces] = useState([]);
  const [viewVersion, setViewVersion] = useState(0);

  // Refresh the visible-area information after map movement.
  useMapEvents({
    moveend() {
      setViewVersion(version => version + 1);
    },

    zoomend() {
      setViewVersion(version => version + 1);
    }
  });

  // Load businesses around the currently visible map area.
  useEffect(() => {
    let controller;
    let timer;

    if (map.getZoom() < 14) {
      setPlaces([]);
      return;
    }

    timer = setTimeout(async () => {
      controller = new AbortController();

      const bounds = map.getBounds();

      const south = bounds.getSouth();
      const west = bounds.getWest();
      const north = bounds.getNorth();
      const east = bounds.getEast();

      const query = `
        [out:json][timeout:25];
        (
          nwr["name"]["shop"](${south},${west},${north},${east});
          nwr["name"]["amenity"](${south},${west},${north},${east});
          nwr["name"]["tourism"](${south},${west},${north},${east});
          nwr["name"]["leisure"](${south},${west},${north},${east});
          nwr["name"]["craft"](${south},${west},${north},${east});
        );
        out center tags;
      `;

      try {
        const response = await fetch(
          'https://ovp.dresel.systems/api-as/interpreter',
          {
            method: 'POST',
            headers: {
              'Content-Type':
                'application/x-www-form-urlencoded'
            },
            body: new URLSearchParams({
              data: query
            }),
            signal: controller.signal
          }
        );

        if (!response.ok) {
          throw new Error('Nearby places search failed.');
        }

        const data = await response.json();

        const results = data.elements
          .map(element => {
            const latitude =
              element.lat ?? element.center?.lat;

            const longitude =
              element.lon ?? element.center?.lon;

            if (
              latitude == null ||
              longitude == null ||
              !element.tags?.name
            ) {
              return null;
            }

            const details = getPlaceDetails(element.tags);

            return {
              id: `${element.type}-${element.id}`,
              name: element.tags.name,
              position: [latitude, longitude],
              ...details
            };
          })
          .filter(Boolean);

        setPlaces(results);

      } catch (error) {
        if (error.name !== 'AbortError') {
          console.error(
            'Nearby places error:',
            error
          );
        }
      }
    }, 600);

    return () => {
      clearTimeout(timer);

      if (controller) {
        controller.abort();
      }
    };
  }, [map, viewVersion]);

  // Calculate which labels can fit without overlapping.
  const visible = useMemo(
    () => getVisiblePlaces(places, map),
    [places, map, viewVersion]
  );

  return (
    <>
      {visible.markers.map(place => (
        <CircleMarker
          key={place.id}
          center={place.position}
          radius={4}
          pathOptions={{
            color: '#ffffff',
            weight: 1,
            fillColor: place.color,
            fillOpacity: 1
          }}
        >
          {visible.labelIds.has(place.id) && (
            <Tooltip
              permanent
              direction="top"
              offset={[0, -5]}
              className="poi-map-label"
            >
              <span className="poi-label-content">
                <span className="poi-label-icon">
                  {place.icon}
                </span>

                <span>{place.name}</span>
              </span>
            </Tooltip>
          )}
        </CircleMarker>
      ))}
    </>
  );
}