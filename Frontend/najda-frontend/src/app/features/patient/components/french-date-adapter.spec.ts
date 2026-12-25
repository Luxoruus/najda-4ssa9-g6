import { TestBed } from '@angular/core/testing';
import { FrenchDateAdapter } from './french-date-adapter';

describe('FrenchDateAdapter', () => {
  let adapter: FrenchDateAdapter;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [FrenchDateAdapter] });
    adapter = TestBed.inject(FrenchDateAdapter);
  });

  it('lit une date tapée au format JJ/MM/AAAA', () => {
    const date = adapter.parse('14/02/1941')!;
    expect([date.getFullYear(), date.getMonth(), date.getDate()]).toEqual([1941, 1, 14]);
  });

  it('accepte aussi les points et les tirets', () => {
    expect(adapter.parse('5.9.1947')!.getMonth()).toBe(8);
    expect(adapter.parse('05-09-1947')!.getDate()).toBe(5);
  });

  it('refuse une date qui n\'existe pas', () => {
    expect(adapter.isValid(adapter.parse('31/02/1941')!)).toBe(false);
  });

  it('laisse un champ vide à null', () => {
    expect(adapter.parse('')).toBeNull();
  });
});
