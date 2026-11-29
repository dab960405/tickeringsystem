import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { expect, it, vi } from 'vitest';
import { Auth } from '../core/auth';
import { Ticket } from '../core/models';
import { TicketingApi } from '../core/ticketing-api';
import { Tickets } from './tickets';

it('sends a valid ticket to the browser print dialog when the buyer selects Print tickets', async () => {
  const ticket: Ticket = {
    code: 'synthetic-ticket',
    orderId: 'synthetic-order',
    ticketTypeId: 'general',
    unitId: 'synthetic-unit',
    status: 'VALID',
  };
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      { provide: Auth, useValue: { signedIn: signal(true) } },
      { provide: TicketingApi, useValue: { tickets: () => of([ticket]) } },
    ],
  });
  const print = vi.spyOn(window, 'print').mockImplementation(() => undefined);
  try {
    const fixture = TestBed.createComponent(Tickets);
    await fixture.whenStable();
    fixture.detectChanges();
    const view: HTMLElement = fixture.nativeElement;
    view.querySelector<HTMLButtonElement>('#print-tickets')!.click();
    expect(view.textContent).toContain(ticket.code);
    expect(print).toHaveBeenCalledOnce();
  } finally {
    print.mockRestore();
  }
});
