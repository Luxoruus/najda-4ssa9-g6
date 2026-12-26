import {
  ambulanceHtml, ambulanceIcon, AmbulanceMarker, destinationHtml, destinationIcon, escapeHtml, pointIcon,
} from './marker-icons';

const marker: AmbulanceMarker = { id: '1', activity: 'MISSION', heading: 90.4, speedKmh: 54, selected: false };

describe('marker icons', () => {
  const render = (html: string) => {
    const element = document.createElement('div');
    element.innerHTML = html;
    return element;
  };

  it('shows activity, heading and speed', () => {
    const element = render(ambulanceHtml(marker));

    expect(element.querySelector('.lt-amb')!.className).toBe('lt-amb lt-mission');
    expect(element.querySelector('.lt-arrow')!.getAttribute('transform')).toBe('rotate(90 22 22)');
    expect(element.querySelector('.lt-label')!.textContent).toBe('#1 · 54 km/h');
  });

  it('marks arrival and selection, and hides a zero speed', () => {
    const element = render(ambulanceHtml({ ...marker, activity: 'ARRIVED', speedKmh: 0, selected: true }));

    expect(element.querySelector('.lt-amb')!.className).toBe('lt-amb lt-arrived lt-selected');
    expect(element.querySelector('.lt-label')!.textContent).toBe('#1');
  });

  it('never injects markup from an ambulance id', () => {
    const id = '<img src=x onerror="alert(1)">';
    const element = render(ambulanceHtml({ ...marker, id }));

    expect(element.querySelector('img')).toBeNull();
    expect(element.querySelector('.lt-label')!.textContent).toContain(id);
    expect(escapeHtml(`&'"`)).toBe('&#38;&#39;&#34;');
  });

  it('distinguishes patient, hospital and unknown destinations', () => {
    expect(destinationHtml('PATIENT')).toContain('lt-patient');
    expect(destinationHtml('HOSPITAL')).toContain('lt-hospital');
    expect(destinationHtml(null)).toContain('lt-unknown');
  });

  it('builds divIcons, so no Leaflet image is ever requested', () => {
    for (const icon of [ambulanceIcon(marker), destinationIcon('HOSPITAL'), pointIcon('A')]) {
      expect(icon.options.className).toBe('lt-icon');
      expect(icon.options.iconUrl).toBeUndefined();
      expect(icon.options.iconAnchor).toBeDefined();
    }
  });
});
