import { Component, inject } from '@angular/core';
import { forkJoin } from 'rxjs';
import { ApiService, HabitDay } from '../../core/api.service';

interface WeekDay {
  label: string;
  date: string;
  shortDate: string;
}

@Component({
  selector: 'app-habits',
  standalone: true,
  templateUrl: './habits.html',
  styleUrl: './habits.scss'
})
export class Habits {
  api = inject(ApiService);
  items: HabitDay[] = [];
  loading = true;
  error = '';
  weekDays: WeekDay[] = [];
  todayDate = '';
  completionMap: Record<number, string[]> = {};

  constructor() {
    this.buildWeek();
    this.load();
  }

  buildWeek() {
    const today = new Date();
    this.todayDate = this.api.localIsoDate(today);

    const dayOfWeek = today.getDay();
    const mondayOffset = dayOfWeek === 0 ? -6 : 1 - dayOfWeek;
    const monday = new Date(today);
    monday.setHours(12, 0, 0, 0);
    monday.setDate(today.getDate() + mondayOffset);

    const fullLabels = [
      'Segunda-feira',
      'Terça-feira',
      'Quarta-feira',
      'Quinta-feira',
      'Sexta-feira',
      'Sábado',
      'Domingo'
    ];

    this.weekDays = fullLabels.map((label, index) => {
      const date = new Date(monday);
      date.setDate(monday.getDate() + index);

      return {
        label,
        date: this.api.localIsoDate(date),
        shortDate: String(date.getDate()).padStart(2, '0') + '/' + String(date.getMonth() + 1).padStart(2, '0')
      };
    });
  }

  load() {
    this.loading = true;
    this.error = '';

    this.api.today().subscribe({
      next: dashboard => {
        this.items = dashboard.habits;
        this.loading = false;
        this.loadWeekCompletions();
      },
      error: error => {
        console.error('Erro ao carregar hábitos:', error);
        this.error = 'Não foi possível carregar os hábitos.';
        this.loading = false;
      }
    });
  }

  loadWeekCompletions() {
    if (!this.weekDays.length) return;

    forkJoin(
      this.weekDays.map(day => this.api.habitCompletions(day.date))
    ).subscribe({
      next: responses => {
        const map: Record<number, string[]> = {};

        responses.forEach((completions, index) => {
          const date = this.weekDays[index].date;

          completions.forEach(completion => {
            const habitId = completion.habit?.id;
            if (!habitId) return;

            if (!map[habitId]) map[habitId] = [];
            map[habitId].push(date);
          });
        });

        this.completionMap = map;
        this.syncTodayStatus();
      },
      error: error => {
        console.error('Erro ao carregar a semana dos hábitos:', error);
        this.error = 'Os hábitos carregaram, mas não foi possível carregar a semana.';
      }
    });
  }

  isCompleted(habitId: number, date: string) {
    return this.completionMap[habitId]?.includes(date) ?? false;
  }

  toggleDay(habit: HabitDay, date: string) {
    const wasCompleted = this.isCompleted(habit.id, date);

    if (!this.completionMap[habit.id]) this.completionMap[habit.id] = [];

    if (wasCompleted) {
      this.completionMap[habit.id] = this.completionMap[habit.id].filter(item => item !== date);
    } else {
      this.completionMap[habit.id] = [...this.completionMap[habit.id], date];
    }

    this.syncTodayStatus();

    this.api.toggleHabit(habit.id, date).subscribe({
      error: error => {
        console.error('Erro ao atualizar hábito:', error);

        if (wasCompleted) {
          this.completionMap[habit.id] = [...(this.completionMap[habit.id] ?? []), date];
        } else {
          this.completionMap[habit.id] = (this.completionMap[habit.id] ?? []).filter(item => item !== date);
        }

        this.syncTodayStatus();
        this.error = 'Não foi possível atualizar este dia. Tente novamente.';
      }
    });
  }

  syncTodayStatus() {
    this.items = this.items.map(habit => ({
      ...habit,
      completed: this.isCompleted(habit.id, this.todayDate)
    }));
  }

  add() {
    const name = prompt('Nome do hábito:');
    if (!name?.trim()) return;

    this.api.createHabit({
      name: name.trim(),
      active: true
    }).subscribe({
      next: () => this.load(),
      error: error => {
        console.error('Erro ao criar hábito:', error);
        this.error = 'Não foi possível criar o hábito.';
      }
    });
  }

  toggle(habit: HabitDay) {
    this.toggleDay(habit, this.todayDate);
  }
}
