import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { Accounts } from './accounts';
import { API } from '../config/api.config';

describe('Accounts', () => {
  let fixture: ComponentFixture<Accounts>;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Accounts],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(Accounts);
    httpMock = TestBed.inject(HttpTestingController);
  });

  it('should display accounts returned by the gateway', async () => {
    httpMock.expectOne(API.accounts).flush([
      { id: 'abc12345-xyz', balance: 1500, type: 'CURRENT-ACCOUNT', customerId: 1, creationAt: '2026-01-01T10:00:00' },
    ]);
    httpMock.expectOne(API.customers).flush([{ id: 1, name: 'Hicham', email: 'hicham@gmail.com' }]);
    await fixture.whenStable();

    const rows = (fixture.nativeElement as HTMLElement).querySelectorAll('tbody tr');
    expect(rows.length).toBe(1);
    expect(rows[0].textContent).toContain('Hicham');
  });

  it('should show an error message when the gateway is down', async () => {
    httpMock.expectOne(API.accounts).error(new ProgressEvent('error'), { status: 0 });
    httpMock.expectOne(API.customers).error(new ProgressEvent('error'), { status: 0 });
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).querySelector('.alert-danger')?.textContent).toContain('injoignable');
  });
});
