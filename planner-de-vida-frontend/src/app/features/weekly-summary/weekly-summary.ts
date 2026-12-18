import { ChangeDetectorRef, Component, inject, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatIconModule } from '@angular/material/icon';
import { forkJoin } from 'rxjs';
import { finalize } from 'rxjs/operators';
import {
  ApiService,
  Habit,
  HabitCompletion,
  MedicationReport,
  MoodEntry,
  MoodType,
  PlannerEvent
} from '../../core/api.service';

interface MoodOption {
  mood: MoodType;
  emoji: string;
  label: string;
}

interface HabitSummary {
  id: number;
  name: string;
  completionDates: string[];
}

interface WeeklySummaryData {
  from: string;
  to: string;
  generatedAt: Date;
  moods: MoodEntry[];
  medications: MedicationReport;
  habits: HabitSummary[];
  events: PlannerEvent[];
}

@Component({
  selector: 'app-weekly-summary',
  standalone: true,
  imports: [FormsModule, MatIconModule],
  templateUrl: './weekly-summary.html',
  styleUrl: './weekly-summary.scss'
})
export class WeeklySummary implements OnInit {
  private api = inject(ApiService);
  private cdr = inject(ChangeDetectorRef);

  readonly today = this.api.isoToday();
  readonly moodOptions: MoodOption[] = [
    { mood: 'happy', emoji: '😄', label: 'Feliz' },
    { mood: 'sad', emoji: '😢', label: 'Triste' },
    { mood: 'apathetic', emoji: '😑', label: 'Apática' },
    { mood: 'anxious', emoji: '😰', label: 'Ansiosa' },
    { mood: 'angry', emoji: '😠', label: 'Estressada' },
    { mood: 'fatigued', emoji: '😴', label: 'Fadigada' }
  ];

  endDate = this.today;
  loading = false;
  error = '';
  summary: WeeklySummaryData | null = null;
  moodTotals: Array<MoodOption & { count: number }> = [];
  habitCompletionCount = 0;
  completedEventCount = 0;

  ngOnInit(): void {
    this.loadSummary();
  }

  get canPrint(): boolean {
    return !!this.summary && this.summary.to === this.endDate && !this.loading;
  }

  get medicationTakenCount(): number {
    return this.summary?.medications.entries.filter(entry => entry.taken).length ?? 0;
  }

  get medicationUnrecordedCount(): number {
    return this.summary
      ? this.summary.medications.entries.length - this.medicationTakenCount
      : 0;
  }

  loadSummary(): void {
    if (!this.endDate || this.endDate > this.today) {
      this.error = 'Escolha uma data final válida, até hoje.';
      this.summary = null;
      return;
    }

    const to = this.endDate;
    const from = this.daysBefore(to, 6);
    this.loading = true;
    this.error = '';
    this.summary = null;

    forkJoin({
      moods: this.api.moodEntries(),
      medications: this.api.medicationReport(from, to),
      habits: this.api.habits(),
      completions: this.api.habitCompletionsMonth(from, to),
      events: this.api.eventRange(from, to)
    }).pipe(
      finalize(() => {
        this.loading = false;
        this.cdr.detectChanges();
      })
    ).subscribe({
      next: data => {
        const fromTime = new Date(`${from}T00:00:00`).getTime();
        const toExclusive = new Date(`${this.daysAfter(to, 1)}T00:00:00`).getTime();
        const moods = data.moods
          .filter(entry => {
            const recordedAt = Date.parse(entry.recordedAt);
            return Number.isFinite(recordedAt) && recordedAt >= fromTime && recordedAt < toExclusive;
          })
          .sort((a, b) => Date.parse(a.recordedAt) - Date.parse(b.recordedAt));

        const habits = this.buildHabitSummaries(data.habits, data.completions);
        const events = [...data.events].sort((a, b) =>
          a.eventDate.localeCompare(b.eventDate) ||
          (a.startTime ?? '').localeCompare(b.startTime ?? '')
        );

        this.summary = {
          from,
          to,
          generatedAt: new Date(),
          moods,
          medications: data.medications,
          habits,
          events
        };
        this.moodTotals = this.moodOptions
          .map(option => ({
            ...option,
            count: moods.filter(entry => entry.mood === option.mood).length
          }))
          .filter(option => option.count > 0);
        this.habitCompletionCount = habits.reduce(
          (total, habit) => total + habit.completionDates.length,
          0
        );
        this.completedEventCount = events.filter(event => event.completed).length;
      },
      error: error => {
        console.error('Erro ao carregar resumo semanal:', error);
        this.summary = null;
        this.error = 'Não foi possível gerar o resumo. Tente novamente.';
      }
    });
  }

  printSummary(): void {
    if (!this.canPrint) return;

    const printClass = 'weekly-summary-printing';
    document.body.classList.add(printClass);
    window.addEventListener('afterprint', () => document.body.classList.remove(printClass), { once: true });
    window.print();
  }

  moodLabel(mood: MoodType): string {
    return this.moodOptions.find(option => option.mood === mood)?.label ?? mood;
  }

  moodEmoji(mood: MoodType): string {
    return this.moodOptions.find(option => option.mood === mood)?.emoji ?? '';
  }

  formatDate(date: string): string {
    return new Date(`${date}T12:00:00`).toLocaleDateString('pt-BR', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric'
    });
  }

  formatMoodDate(date: string): string {
    return new Intl.DateTimeFormat('pt-BR', {
      weekday: 'short',
      day: '2-digit',
      month: '2-digit',
      hour: '2-digit',
      minute: '2-digit'
    }).format(new Date(date));
  }

  formatCompletionDates(dates: string[]): string {
    return dates.map(date => this.formatDate(date)).join(', ');
  }

  formatTime(time?: string | null): string {
    return time ? time.slice(0, 5) : 'Horário não informado';
  }

  private daysBefore(date: string, days: number): string {
    const value = new Date(`${date}T12:00:00`);
    value.setDate(value.getDate() - days);
    return this.api.localIsoDate(value);
  }

  private daysAfter(date: string, days: number): string {
    const value = new Date(`${date}T12:00:00`);
    value.setDate(value.getDate() + days);
    return this.api.localIsoDate(value);
  }

  private buildHabitSummaries(habits: Habit[], completions: HabitCompletion[]): HabitSummary[] {
    const summaries = new Map<number, HabitSummary>();
    for (const habit of habits) {
      summaries.set(habit.id, { id: habit.id, name: habit.name, completionDates: [] });
    }
    for (const completion of completions) {
      const habitId = completion.habit.id;
      const summary = summaries.get(habitId) ?? {
        id: habitId,
        name: completion.habit.name,
        completionDates: []
      };
      summary.completionDates.push(completion.completionDate);
      summaries.set(habitId, summary);
    }
    return [...summaries.values()]
      .map(habit => ({
        ...habit,
        completionDates: [...new Set(habit.completionDates)].sort()
      }))
      .sort((a, b) => a.name.localeCompare(b.name, 'pt-BR'));
  }
}
