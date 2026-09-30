import { Component, HostListener, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ChangeDetectorRef } from '@angular/core';
import { forkJoin } from 'rxjs';
import { ApiService, PlannerEvent } from '../../core/api.service';

interface CalendarDay {
  date: string;
  day: number;
  currentMonth: boolean;
  today: boolean;
}

@Component({
  selector: 'app-monthly-planner',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './monthly-planner.html',
  styleUrl: './monthly-planner.scss'
})
export class MonthlyPlanner {
  api = inject(ApiService);
  private cdr = inject(ChangeDetectorRef);

  items: PlannerEvent[] = [];
  calendarDays: CalendarDay[] = [];
  monthLabel = '';
  cursor = new Date();

  weekLabels = ['DOM', 'SEG', 'TER', 'QUA', 'QUI', 'SEX', 'SÁB'];
  loading = true;
  error = '';
  monthlyNotes = '';
  private notesKey = '';

  constructor() {
    this.cursor = new Date(this.cursor.getFullYear(), this.cursor.getMonth(), 1);
    this.buildCalendar();
    this.load();
  }

  @HostListener('window:planner-events-changed')
  onPlannerEventsChanged() {
    this.load();
  }

  load() {
    this.loading = true;
    this.error = '';

    const start = this.api.localIsoDate(
      new Date(this.cursor.getFullYear(), this.cursor.getMonth(), 1)
    );
    const end = this.api.localIsoDate(
      new Date(this.cursor.getFullYear(), this.cursor.getMonth() + 1, 0)
    );

    this.api.eventRange(start, end).subscribe({
      next: events => {
        const rangeEvents = events ?? [];

        // A agenda diária e o planner semanal usam a mesma API.
        // Se o endpoint de intervalo retornar vazio, fazemos uma segunda
        // leitura por dia para garantir que o mensal nunca fique dessincronizado.
        if (rangeEvents.length > 0) {
          this.items = rangeEvents;
          this.loading = false;
          this.cdr.detectChanges();
          return;
        }

        const year = this.cursor.getFullYear();
        const month = this.cursor.getMonth();
        const daysInMonth = new Date(year, month + 1, 0).getDate();
        const requests = Array.from({ length: daysInMonth }, (_, index) => {
          const date = this.api.localIsoDate(new Date(year, month, index + 1));
          return this.api.events(date);
        });

        forkJoin(requests).subscribe({
          next: dailyResults => {
            this.items = dailyResults
              .flat()
              .sort((a, b) =>
                a.eventDate.localeCompare(b.eventDate) ||
                (a.startTime ?? '99:99').localeCompare(b.startTime ?? '99:99')
              );
            this.loading = false;
            this.cdr.detectChanges();
          },
          error: err => {
            console.error('Erro ao sincronizar dias do calendário mensal:', err);
            this.items = [];
            this.loading = false;
            this.error = 'Não foi possível sincronizar os compromissos deste mês.';
            this.cdr.detectChanges();
          }
        });
      },
      error: err => {
        console.error('Erro ao carregar calendário mensal:', err);
        this.items = [];
        this.loading = false;
        this.error = 'Não foi possível carregar os compromissos deste mês.';
        this.cdr.detectChanges();
      }
    });
  }

  buildCalendar() {
    const year = this.cursor.getFullYear();
    const month = this.cursor.getMonth();

    this.notesKey = `planner-monthly-notes-${year}-${String(month + 1).padStart(2, '0')}`;
    if (typeof window !== 'undefined') {
      this.monthlyNotes = window.localStorage.getItem(this.notesKey) ?? '';
    }

    this.monthLabel = new Intl.DateTimeFormat('pt-BR', {
      month: 'long',
      year: 'numeric'
    }).format(this.cursor);

    const firstWeekday = new Date(year, month, 1).getDay();
    const daysInMonth = new Date(year, month + 1, 0).getDate();
    const previousMonthDays = new Date(year, month, 0).getDate();
    const today = this.api.isoToday();

    this.calendarDays = [];

    const totalCells = Math.ceil((firstWeekday + daysInMonth) / 7) * 7;

    for (let i = 0; i < totalCells; i++) {
      const dayIndex = i - firstWeekday + 1;
      let date: Date;
      let currentMonth = true;

      if (dayIndex < 1) {
        date = new Date(year, month - 1, previousMonthDays + dayIndex);
        currentMonth = false;
      } else if (dayIndex > daysInMonth) {
        date = new Date(year, month + 1, dayIndex - daysInMonth);
        currentMonth = false;
      } else {
        date = new Date(year, month, dayIndex);
      }

      const iso = this.api.localIsoDate(date);

      this.calendarDays.push({
        date: iso,
        day: date.getDate(),
        currentMonth,
        today: iso === today
      });
    }
  }

  eventsFor(date: string): PlannerEvent[] {
    return this.items
      .filter(event => event.eventDate === date)
      .sort((a, b) => (a.startTime ?? '99:99').localeCompare(b.startTime ?? '99:99'));
  }

  previousMonth() {
    this.cursor = new Date(this.cursor.getFullYear(), this.cursor.getMonth() - 1, 1);
    this.buildCalendar();
    this.load();
  }

  nextMonth() {
    this.cursor = new Date(this.cursor.getFullYear(), this.cursor.getMonth() + 1, 1);
    this.buildCalendar();
    this.load();
  }

  goToToday() {
    const today = new Date();
    this.cursor = new Date(today.getFullYear(), today.getMonth(), 1);
    this.buildCalendar();
    this.load();
  }

  eventTime(event: PlannerEvent): string {
    if (!event.startTime) return '';
    return event.startTime.slice(0, 5);
  }

  saveMonthlyNotes() {
    if (typeof window !== 'undefined' && this.notesKey) {
      window.localStorage.setItem(this.notesKey, this.monthlyNotes);
    }
  }

  trackEvent(event: PlannerEvent) {
    return event.id;
  }
}
