import {
  afterNextRender, Component, DestroyRef, effect, ElementRef, inject, input, output, signal, viewChild,
  ViewEncapsulation,
} from '@angular/core';
import * as L from 'leaflet';

import { toKmh } from '../data/geo';
import { LatLng, TargetType, TUNIS_CENTER } from '../data/tracking.models';
import { activityOf, AmbulanceState } from '../data/tracking.state';
import { ambulanceHtml, ambulanceIcon, AmbulanceMarker, destinationIcon, pointIcon } from './marker-icons';

export interface MapPoint {
  label: string;
  position: LatLng;
}

export interface MapDestination {
  position: LatLng;
  targetType: TargetType | null;
}

export interface MapCircle {
  center: LatLng;
  meters: number;
}

const toLeaflet = (p: LatLng): L.LatLngTuple => [p.latitude, p.longitude];

/** Carte Leaflet / OpenStreetMap : elle affiche ce qu'on lui donne et signale les clics */
@Component({
  selector: 'app-tracking-map',
  template: '<div #map class="lt-canvas" role="application" aria-label="Carte du suivi en direct"></div>',
  styleUrl: './tracking-map.scss',
  // Leaflet crée ses éléments lui-même : les styles (préfixés lt-) ne peuvent pas être encapsulés
  encapsulation: ViewEncapsulation.None,
})
export class TrackingMap {
  readonly ambulances = input<AmbulanceState[]>([]);
  readonly selectedId = input<string | null>(null);
  readonly route = input<LatLng[]>([]);
  readonly draftRoute = input<LatLng[]>([]);
  readonly destination = input<MapDestination | null>(null);
  readonly points = input<MapPoint[]>([]);
  readonly circle = input<MapCircle | null>(null);
  /** Point sur lequel centrer la carte (chaque nouvel objet la déplace) */
  readonly focusPoint = input<LatLng | null>(null);
  /** Recentre la carte quand l'ambulance sélectionnée sort de l'écran */
  readonly follow = input(false);

  readonly ambulanceClick = output<string>();
  readonly mapClick = output<LatLng>();

  private readonly container = viewChild.required<ElementRef<HTMLDivElement>>('map');
  private readonly map = signal<L.Map | null>(null);

  private readonly markers = new Map<string, { marker: L.Marker; html: string }>();
  private readonly overlays = L.layerGroup();
  private readonly routeLines = L.layerGroup();
  private fittedFleet = false;
  private fittedId: string | null = null;
  private fittedRoute = '';

  constructor() {
    let observer: ResizeObserver | null = null;

    afterNextRender(() => {
      const element = this.container().nativeElement;
      const map = L.map(element, { center: toLeaflet(TUNIS_CENTER), zoom: 13 });
      L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        maxZoom: 19,
        attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
      }).addTo(map);
      this.routeLines.addTo(map);
      this.overlays.addTo(map);
      map.on('click', (e: L.LeafletMouseEvent) =>
        this.mapClick.emit({ latitude: e.latlng.lat, longitude: e.latlng.lng }));
      observer = new ResizeObserver(() => map.invalidateSize());
      observer.observe(element);
      this.map.set(map);
    });

    inject(DestroyRef).onDestroy(() => {
      observer?.disconnect();
      this.map()?.remove();
    });

    effect(() => this.drawAmbulances());
    effect(() => this.drawRoutes());
    effect(() => this.drawOverlays());
    effect(() => this.focus());
    effect(() => this.showCircle());
    effect(() => this.showFocusPoint());
  }

  /** Dézoome quand la zone de recherche dépasse de l'écran : sinon son contour reste invisible */
  private showCircle(): void {
    const map = this.map();
    const circle = this.circle();
    if (!map || !circle) {
      return;
    }
    const bounds = L.latLng(toLeaflet(circle.center)).toBounds(circle.meters * 2);
    if (!map.getBounds().contains(bounds)) {
      map.fitBounds(bounds);
    }
  }

  private showFocusPoint(): void {
    const map = this.map();
    const point = this.focusPoint();
    if (map && point) {
      map.panTo(toLeaflet(point));
    }
  }

  private drawAmbulances(): void {
    const map = this.map();
    const ambulances = this.ambulances().filter((a) => a.position);
    const selectedId = this.selectedId();
    if (!map) {
      return;
    }
    const seen = new Set(ambulances.map((a) => a.id));
    for (const [id, entry] of this.markers) {
      if (!seen.has(id)) {
        entry.marker.remove();
        this.markers.delete(id);
      }
    }
    for (const a of ambulances) {
      const view: AmbulanceMarker = {
        id: a.id,
        activity: activityOf(a),
        heading: a.heading,
        speedKmh: toKmh(a.speed),
        selected: a.id === selectedId,
      };
      const html = ambulanceHtml(view);
      let entry = this.markers.get(a.id);
      if (!entry) {
        const marker = L.marker(toLeaflet(a.position!), { icon: ambulanceIcon(view), title: `Ambulance ${a.id}` })
          .on('click', () => this.ambulanceClick.emit(a.id))
          .addTo(map);
        entry = { marker, html };
        this.markers.set(a.id, entry);
      } else {
        entry.marker.setLatLng(toLeaflet(a.position!));
        // on ne recrée l'icône que si son apparence change
        if (entry.html !== html) {
          entry.marker.setIcon(ambulanceIcon(view));
          entry.html = html;
        }
      }
      entry.marker.setZIndexOffset(view.selected ? 1000 : 0);
    }
  }

  private drawRoutes(): void {
    const route = this.route();
    const draft = this.draftRoute();
    this.routeLines.clearLayers();
    if (draft.length > 1) {
      this.routeLines.addLayer(L.polyline(draft.map(toLeaflet), { className: 'lt-route-draft', interactive: false }));
    }
    if (route.length > 1) {
      this.routeLines.addLayer(L.polyline(route.map(toLeaflet), { className: 'lt-route', interactive: false }));
    }
  }

  private drawOverlays(): void {
    const destination = this.destination();
    const points = this.points();
    const circle = this.circle();
    this.overlays.clearLayers();
    if (circle) {
      this.overlays.addLayer(L.circle(toLeaflet(circle.center),
        { radius: circle.meters, className: 'lt-radius', interactive: false }));
    }
    if (destination) {
      this.overlays.addLayer(L.marker(toLeaflet(destination.position),
        { icon: destinationIcon(destination.targetType), interactive: false, keyboard: false }));
    }
    for (const point of points) {
      this.overlays.addLayer(L.marker(toLeaflet(point.position),
        { icon: pointIcon(point.label), interactive: false, keyboard: false }));
    }
  }

  /** Cadre la flotte une fois, puis la sélection quand elle (ou son itinéraire) change */
  private focus(): void {
    const map = this.map();
    const ambulances = this.ambulances();
    const selectedId = this.selectedId();
    const route = this.route();
    const draft = this.draftRoute();
    const circle = this.circle();
    if (!map) {
      return;
    }
    if (!selectedId) {
      this.fittedId = null;
    }
    const selected = ambulances.find((a) => a.id === selectedId);
    // un itinéraire calculé à la demande passe avant celui de la sélection
    const path = draft.length > 1 ? draft : route;
    const end = path.length > 1 ? path[path.length - 1] : null;
    const routeKey = end ? `${selectedId}|${end.latitude},${end.longitude}` : '';

    if (routeKey && routeKey !== this.fittedRoute) {
      this.fittedRoute = routeKey;
      this.fittedId = selectedId;
      map.fitBounds(L.latLngBounds(path.map(toLeaflet)), { padding: [60, 60], maxZoom: 16 });
    } else if (selected?.position && selected.id !== this.fittedId) {
      this.fittedId = selected.id;
      map.setView(toLeaflet(selected.position), Math.max(map.getZoom(), 14));
    } else if (selected?.position && this.follow() && !map.getBounds().contains(toLeaflet(selected.position))) {
      map.panTo(toLeaflet(selected.position));
    } else if (!selectedId && !circle && !this.fittedFleet) {
      const positions = ambulances.flatMap((a) => (a.position ? [toLeaflet(a.position)] : []));
      if (positions.length) {
        this.fittedFleet = true;
        map.fitBounds(L.latLngBounds(positions), { padding: [60, 60], maxZoom: 14 });
      }
    }
  }
}
