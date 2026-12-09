import { Component, input } from '@angular/core';

@Component({
  selector: 'app-stat-card',
  standalone: true,
  templateUrl: './stat-card.html',
  styleUrl: './stat-card.scss'
})
export class StatCard {
  icon = input.required<string>();
  colorType = input.required<'primary' | 'success' | 'warning' | 'danger'>();
  value = input.required<string>();
  label = input.required<string>();
  trendIcon = input.required<string>();
  trendValue = input.required<string>();
  trendType = input.required<'positive' | 'neutral' | 'negative'>();
}
