import { formatDistance, formatDuration, haversineMeters, remainingAlongPath, toKmh } from './geo';

const at = (latitude: number, longitude: number) => ({ latitude, longitude });

describe('geo', () => {
  // aller vers le nord puis vers l'est : environ 1,11 km puis 0,89 km
  const path = [at(36.8, 10.18), at(36.81, 10.18), at(36.81, 10.19)];

  it('measures great-circle distances', () => {
    expect(haversineMeters(at(36, 10), at(37, 10))).toBeCloseTo(111_195, -1);
    expect(haversineMeters(at(36.8, 10.18), at(36.8, 10.18))).toBe(0);
  });

  it('measures what is left along the route, around the corner', () => {
    const whole = haversineMeters(path[0], path[1]) + haversineMeters(path[1], path[2]);

    expect(remainingAlongPath(path, path[0])).toBeCloseTo(whole, 0);
    expect(remainingAlongPath(path, at(36.805, 10.1801))).toBeCloseTo(whole - haversineMeters(path[0], at(36.805, 10.18)), 0);
    expect(remainingAlongPath(path, path[2])).toBeCloseTo(0, 0);
  });

  it('returns null off the route or without one', () => {
    expect(remainingAlongPath(path, at(36.85, 10.25))).toBeNull();
    expect(remainingAlongPath([], at(36.8, 10.18))).toBeNull();
    expect(remainingAlongPath([path[0]], path[0])).toBeNull();
  });

  it('formats in French', () => {
    expect(formatDistance(846)).toBe('850 m');
    expect(formatDistance(3240)).toBe('3,2 km');
    expect(formatDuration(42)).toBe('42 s');
    expect(formatDuration(245)).toBe('4 min 05 s');
    expect(formatDuration(3720)).toBe('1 h 02 min');
  });

  it('converts metres per second to km/h', () => {
    expect(toKmh(15)).toBe(54);
  });
});
