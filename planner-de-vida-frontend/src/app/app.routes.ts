import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'today' },
  { path: 'today', loadComponent: () => import('./features/today/today').then(m => m.Today) },
  { path: 'weekly-planner', loadComponent: () => import('./features/weekly-planner/weekly-planner').then(m => m.WeeklyPlanner) },
  { path: 'monthly-planner', loadComponent: () => import('./features/monthly-planner/monthly-planner').then(m => m.MonthlyPlanner) },
  { path: 'goals', loadComponent: () => import('./features/goals/goals').then(m => m.Goals) },
  { path: 'habits', loadComponent: () => import('./features/habits/habits').then(m => m.Habits) },
  { path: 'notes', loadComponent: () => import('./features/notes/notes').then(m => m.Notes) },
  { path: 'metric', loadComponent: () => import('./features/metric/metric').then(m => m.Metric) },
  { path: 'life-wheel', loadComponent: () => import('./features/life-wheel/life-wheel').then(m => m.LifeWheel) },
  { path: '**', redirectTo: 'today' }
];
