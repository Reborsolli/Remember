import { Component, inject } from '@angular/core';
import { ApiService, HabitDay } from '../../core/api.service';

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

  constructor() {
    this.load();
  }

  load() {
    this.loading = true;
    this.error = '';

    this.api.today().subscribe({
      next: dashboard => {
        this.items = dashboard.habits;
        this.loading = false;
      },
      error: error => {
        console.error('Erro ao carregar hábitos:', error);
        this.error = 'Não foi possível carregar os hábitos.';
        this.loading = false;
      }
    });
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
    this.api.toggleHabit(habit.id).subscribe({
      next: () => this.load(),
      error: error => {
        console.error('Erro ao marcar hábito:', error);
        this.error = 'Não foi possível atualizar este hábito.';
      }
    });
  }
}
