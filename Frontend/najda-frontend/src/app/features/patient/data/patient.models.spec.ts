import { ageOf, fromIsoDate, initialsOf, splitList, toIsoDate } from './patient.models';

describe('patient.models', () => {
  it('calcule l\'âge selon que l\'anniversaire est passé ou non', () => {
    const today = new Date(2026, 11, 25);
    expect(ageOf('1944-03-12', today)).toBe(82);
    expect(ageOf('1944-12-26', today)).toBe(81);
    expect(ageOf('1944-12-25', today)).toBe(82);
  });

  it('convertit les dates sans décalage de fuseau horaire', () => {
    expect(toIsoDate(new Date(1941, 1, 14))).toBe('1941-02-14');
    expect(toIsoDate(fromIsoDate('1947-09-05'))).toBe('1947-09-05');
  });

  it('découpe une liste sans couper les décimales', () => {
    expect(splitList('Iode, latex')).toEqual(['Iode', 'latex']);
    expect(splitList('Bisoprolol 2,5 mg')).toEqual(['Bisoprolol 2,5 mg']);
    expect(splitList('Metformine 500 mg\nFurosémide 40 mg; Calcium')).toEqual(['Metformine 500 mg', 'Furosémide 40 mg', 'Calcium']);
    expect(splitList(null)).toEqual([]);
  });

  it('donne les initiales d\'un nom', () => {
    expect(initialsOf('Mongi Sghari')).toBe('MS');
    expect(initialsOf('Zohra Ben Salah')).toBe('ZB');
  });
});
