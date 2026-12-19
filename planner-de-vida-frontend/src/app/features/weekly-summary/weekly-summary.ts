import { ChangeDetectorRef, Component, inject, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatIconModule } from '@angular/material/icon';
import { finalize } from 'rxjs/operators';
import {
  ApiService,
  DailyEnergy,
  MedicationReport,
  MoodEntry,
  MoodType,
  PlannerEvent,
  WeeklySummaryHabit
} from '../../core/api.service';

interface MoodOption {
  mood: MoodType;
  emoji: string;
  label: string;
}

interface WeeklySummaryData {
  from: string;
  to: string;
  generatedAt: Date;
  moods: MoodEntry[];
  energy: DailyEnergy[];
  medications: MedicationReport;
  habits: WeeklySummaryHabit[];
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

  energyLabel(level: string): string {
    return level === 'low' ? 'Baixa' : level === 'medium' ? 'Média' : 'Alta';
  }

  energyIcon(level: string): string {
    return level === 'low' ? '🔋' : level === 'medium' ? '🔋' : '⚡';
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

    this.api.weeklySummary(from, to).pipe(
      finalize(() => {
        this.loading = false;
        this.cdr.detectChanges();
      })
    ).subscribe({
      next: data => {
        const moods = [...data.moods]
          .sort((a, b) => Date.parse(a.recordedAt) - Date.parse(b.recordedAt));

        const events = [...data.events].sort((a, b) =>
          a.eventDate.localeCompare(b.eventDate) ||
          (a.startTime ?? '').localeCompare(b.startTime ?? '')
        );

        this.summary = {
          ...data,
          generatedAt: new Date(data.generatedAt),
          moods,
          events
        };
        this.moodTotals = this.moodOptions
          .map(option => ({
            ...option,
            count: moods.filter(entry => entry.mood === option.mood).length
          }))
          .filter(option => option.count > 0);
        this.habitCompletionCount = data.habits.reduce(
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

}
