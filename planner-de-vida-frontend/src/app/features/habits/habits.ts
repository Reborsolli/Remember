import { Component, ElementRef, ViewChild, inject } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { catchError, map, retry, timer, timeout } from 'rxjs';
import { ApiService, HabitDay } from '../../core/api.service';

interface MonthDay {
  day: number;
  date: string;
  isToday: boolean;
}

@Component({
  selector: 'app-habits',
  standalone: true,
  imports: [MatIconModule],
  templateUrl: './habits.html',
  styleUrl: './habits.scss'
})
export class Habits {
  api = inject(ApiService);
  items: HabitDay[] = [];
  loading = true;
  error = '';
  monthDays: MonthDay[] = [];
  todayDate = '';
  completionMap: Record<number, string[]> = {};

  @ViewChild('boardScroll') private boardScroll?: ElementRef<HTMLDivElement>;

  constructor() {
    this.buildMonth();
    this.load();
  }

  buildMonth() {
    const today = new Date();
    this.todayDate = this.api.localIsoDate(today);

    const year = today.getFullYear();
    const month = today.getMonth();
    const totalDays = new Date(year, month + 1, 0).getDate();

    this.monthDays = Array.from({ length: totalDays }, (_, index) => {
      const day = index + 1;
      const date = this.api.localIsoDate(new Date(year, month, day));

      return {
        day,
        date,
        isToday: date === this.todayDate
      };
    });
  }

  load() {
    this.loading = true;
    this.error = '';

    this.api.habits()
      .pipe(
        timeout(5000),
        retry({
          count: 2,
          delay: (_error, attempt) => timer(attempt * 700)
        }),
        catchError(error => {
          throw error;
        })
      )
      .subscribe({
        next: habits => {
          this.items = habits.map(habit => ({
            ...habit,
            completed: false
          }));

          this.loading = false;
          this.loadMonthCompletions();
          this.focusToday();
        },
        error: error => {
          console.error('Erro ao carregar hábitos:', error);

          // Se /api/habits estiver travando, usa os hábitos que já vêm
          // no dashboard. Assim a tela não fica presa em "Carregando".
          this.api.today(this.todayDate)
            .pipe(
              timeout(5000),
              map(dashboard => dashboard.habits ?? [])
            )
            .subscribe({
              next: habits => {
                this.items = habits.map(habit => ({
                  ...habit,
                  completed: false
                }));

                this.loading = false;
                this.error = '';
                this.loadMonthCompletions();
                this.focusToday();
              },
              error: fallbackError => {
                console.error('Fallback do dashboard também falhou:', fallbackError);
                this.error = 'Não foi possível carregar os hábitos. Verifique se o Spring Boot está rodando na porta 8080.';
                this.loading = false;
              }
            });
        }
      });
  }

  loadMonthCompletions() {
    if (!this.monthDays.length) return;

    const start = this.monthDays[0].date;
    const end = this.monthDays[this.monthDays.length - 1].date;

    this.api.habitCompletionsMonth(start, end).subscribe({
      next: completions => {
        const map: Record<number, string[]> = {};

        completions.forEach(completion => {
          const habitId = completion.habit?.id;
          if (!habitId) return;

          if (!map[habitId]) map[habitId] = [];
          map[habitId].push(completion.completionDate);
        });

        this.completionMap = map;
        this.syncTodayStatus();
        this.focusToday();
      },
      error: error => {
        console.error('Erro ao carregar as conclusões do mês:', error);
        this.error = 'Os hábitos carregaram, mas não foi possível carregar os dias do mês.';
      }
    });
  }

  private focusToday() {
    if (typeof window === 'undefined') return;

    window.setTimeout(() => {
      const container = this.boardScroll?.nativeElement;
      const today = container?.querySelector<HTMLElement>('.date-number.is-today');

      if (!container || !today) return;

      const target = Math.max(0, today.offsetLeft - 120);
      container.scrollTo({
        left: target,
        behavior: 'auto'
      });
    }, 0);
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

  habitColor(index: number) {
    const colors = ['#d8a7d8', '#a7a7dc', '#d6b63f', '#58b96f', '#e58c68', '#7e72c9', '#d28bb0', '#a889cf'];
    return colors[index % colors.length];
  }

  toggle(habit: HabitDay) {
    this.toggleDay(habit, this.todayDate);
  }

  completedToday() {
    return this.items.filter(habit => habit.completed).length;
  }
}
