import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { Maintenance } from './maintenance';

describe('Maintenance Component', () => {
  let component: Maintenance;
  let fixture: ComponentFixture<Maintenance>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Maintenance],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Maintenance);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create the Maintenance component', () => {
    expect(component).toBeTruthy();
  });

  it('should have initial active tab as "active"', () => {
    expect(component.activeTab()).toBe('active');
  });

  it('should toggle priority filter', () => {
    component.priorityFilter.set('HIGH');
    expect(component.priorityFilter()).toBe('HIGH');
  });
});

