import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { expect, it } from 'vitest';
import { Catalog } from './catalog';

it('pages the applied catalog filter until the buyer submits a new search', async () => {
  TestBed.configureTestingModule({
    providers: [
      provideRouter([{ path: 'events', component: Catalog }]),
      provideHttpClient(),
      provideHttpClientTesting(),
    ],
  });
  const backend = TestBed.inject(HttpTestingController);
  const harness = await RouterTestingHarness.create();
  const catalog = await harness.navigateByUrl('/events?q=rock', Catalog);
  const page = { content: [], totalElements: 8, totalPages: 2, page: 0, size: 6 };
  backend.expectOne((request) => request.params.get('q') === 'rock').flush(page);
  harness.detectChanges();

  catalog.query.setValue('jazz');
  harness.routeNativeElement!.querySelectorAll<HTMLButtonElement>('.pagination button')[1].click();
  await harness.fixture.whenStable();

  const next = backend.expectOne((request) => request.params.get('page') === '1');
  expect(next.request.params.get('q')).toBe('rock');
  next.flush({ ...page, page: 1 });

  catalog.query.setValue('jazz');
  catalog.search();
  await harness.fixture.whenStable();
  const search = backend.expectOne((request) => request.params.get('q') === 'jazz');
  expect(search.request.params.get('page')).toBe('0');
  search.flush(page);
  backend.verify();
});
