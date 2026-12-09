import { ComponentFixture, TestBed } from '@angular/core/testing';
import { StatCard } from './stat-card';

describe('StatCard', () => {
  let component: StatCard;
  let fixture: ComponentFixture<StatCard>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [StatCard],
    }).compileComponents();

    fixture = TestBed.createComponent(StatCard);
    fixture.componentRef.setInput('icon', 'groups');
    fixture.componentRef.setInput('colorType', 'primary');
    fixture.componentRef.setInput('value', '128');
    fixture.componentRef.setInput('label', 'Active Members');
    fixture.componentRef.setInput('trendIcon', 'trending_up');
    fixture.componentRef.setInput('trendValue', '+5%');
    fixture.componentRef.setInput('trendType', 'positive');
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create and bind required signal inputs', () => {
    expect(component).toBeTruthy();
    expect(component.icon()).toBe('groups');
    expect(component.colorType()).toBe('primary');
    expect(component.value()).toBe('128');
    expect(component.label()).toBe('Active Members');
  });
});
