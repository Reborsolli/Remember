import { ChangeDetectorRef, Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatIconModule } from '@angular/material/icon';
import {
  ApiService,
  Dashboard,
  DailyGoal,
  HabitDay,
  MedicationDay,
  PlannerEvent,
  Priority
} from '../../core/api.service';


interface BoardItem {
  id: string;
  title: string;
  kind: 'Atividade' | 'Compromisso';
  icon: string;
  zone: BoardZone;
}

type BoardZone = 'agora' | 'proximo' | 'mais-tarde' | 'hoje';

interface EventForm {
  title: string;
  description: string;
  eventDate: string;
  startTime: string;
  endTime: string;
  icon: string;
}

@Component({
  selector: 'app-today',
  standalone: true,
  imports: [MatIconModule, FormsModule],
  templateUrl: './today.html',
  styleUrl: './today.scss'
})
export class Today {
  private api = inject(ApiService);
  private cdr = inject(ChangeDetectorRef);

  data: Dashboard | null = null;
  loading = true;
  error = '';

  agendaHours = Array.from({ length: 15 }, (_, i) => i + 7);
  showEventModal = false;
  savingEvent = false;
  editingEvent: PlannerEvent | null = null;
  eventForm: EventForm = this.emptyEventForm();

  boardItems: BoardItem[] = [];
  private draggedBoardId: string | null = null;

  private buildBoardItems(data: Dashboard) {
    const items: BoardItem[] = [];

    data.events.forEach(event => {
      const hour = Number(this.formatTime(event.startTime).split(':')[0]);
      items.push({
        id: `event-${event.id}`,
        title: event.title,
        kind: 'Compromisso',
        icon: event.icon || '📌',
        zone: hour <= new Date().getHours() ? 'agora' : hour <= new Date().getHours() + 2 ? 'proximo' : 'mais-tarde'
      });
    });

    data.priorities.slice(0, 3).forEach(priority => {
      items.push({
        id: `priority-${priority.id}`,
        title: priority.title,
        kind: 'Atividade',
        icon: priority.completed ? '✅' : '🎯',
        zone: 'hoje'
      });
    });

    data.dailyGoals.slice(0, 2).forEach(goal => {
      items.push({
        id: `goal-${goal.id}`,
        title: goal.title,
        kind: 'Atividade',
        icon: goal.completed ? '✅' : '🏆',
        zone: 'hoje'
      });
    });

    this.boardItems = items;
  }

  boardItemsFor(zone: BoardZone) {
    return this.boardItems.filter(item => item.zone === zone);
  }

  dragBoard(item: BoardItem, event: DragEvent) {
    this.draggedBoardId = item.id;
    event.dataTransfer?.setData('text/plain', item.id);
    if (event.dataTransfer) event.dataTransfer.effectAllowed = 'move';
  }

  allowBoardDrop(event: DragEvent) {
    event.preventDefault();
    if (event.dataTransfer) event.dataTransfer.dropEffect = 'move';
  }

  dropBoard(zone: BoardZone, event: DragEvent) {
    event.preventDefault();
    const id = event.dataTransfer?.getData('text/plain') || this.draggedBoardId;
    if (!id) return;

    const item = this.boardItems.find(x => x.id === id);
    if (item) item.zone = zone;

    this.draggedBoardId = null;
    this.cdr.detectChanges();
  }


  constructor() {
    this.load();
  }

  load() {
    this.loading = true;
    this.error = '';
    this.api.today().subscribe({
      next: d => {
        this.data = d;
        this.buildBoardItems(d);
        this.loading = false;
        this.cdr.detectChanges();
      },
      error: e => {
        console.error(e);
        this.error = 'Não foi possível conectar ao backend. Verifique se o Spring Boot está rodando na porta 8080.';
        this.loading = false;
        this.cdr.detectChanges();
      }
    });
  }

  openNewEvent(hour?: number) {
    const date = this.data?.date ?? this.api.isoToday();
    const start = `${String(hour ?? new Date().getHours()).padStart(2, '0')}:00`;
    this.editingEvent = null;
    this.eventForm = {
      title: '',
      description: '',
      eventDate: date,
      startTime: start,
      endTime: this.addHour(start),
      icon: '📌'
    };
    this.showEventModal = true;
  }

  openEvent(event: PlannerEvent) {
    this.editingEvent = event;
    this.eventForm = {
      title: event.title ?? '',
      description: event.description ?? '',
      eventDate: event.eventDate ?? this.data?.date ?? this.api.isoToday(),
      startTime: this.formatTime(event.startTime),
      endTime: event.endTime ? this.formatTime(event.endTime) : this.addHour(this.formatTime(event.startTime)),
      icon: event.icon ?? '📌'
    };
    this.showEventModal = true;
  }

  closeEventModal() {
    if (this.savingEvent) return;
    this.showEventModal = false;
    this.editingEvent = null;
  }

  saveEvent() {
    if (!this.eventForm.title.trim() || !this.eventForm.startTime || !this.eventForm.eventDate) return;

    this.savingEvent = true;
    const payload: Partial<PlannerEvent> = {
      title: this.eventForm.title.trim(),
      description: this.eventForm.description.trim(),
      eventDate: this.eventForm.eventDate,
      startTime: this.eventForm.startTime,
      endTime: this.eventForm.endTime || undefined,
      icon: this.eventForm.icon || '📌',
      completed: this.editingEvent?.completed ?? false
    };

    const request = this.editingEvent
      ? this.api.updateEvent(this.editingEvent.id, payload)
      : this.api.createEvent(payload);

    request.subscribe({
      next: () => {
        this.savingEvent = false;
        this.showEventModal = false;
        this.editingEvent = null;
        this.load();
      },
      error: e => {
        console.error('Erro ao salvar compromisso:', e);
        this.savingEvent = false;
        this.error = 'Não foi possível salvar o compromisso.';
        this.cdr.detectChanges();
      }
    });
  }

  deleteEvent() {
    if (!this.editingEvent || this.savingEvent) return;
    this.savingEvent = true;
    this.api.deleteEvent(this.editingEvent.id).subscribe({
      next: () => {
        this.savingEvent = false;
        this.showEventModal = false;
        this.editingEvent = null;
        this.load();
      },
      error: e => {
        console.error('Erro ao excluir compromisso:', e);
        this.savingEvent = false;
        this.error = 'Não foi possível excluir o compromisso.';
        this.cdr.detectChanges();
      }
    });
  }

  eventsAtHour(hour: number) {
    return (this.data?.events ?? []).filter(event => {
      const time = this.formatTime(event.startTime);
      return Number(time.split(':')[0]) === hour;
    });
  }

  hasEventsAtHour(hour: number) {
    return this.eventsAtHour(hour).length > 0;
  }

  formatTime(t?: string) {
    return t?.slice(0, 5) ?? '';
  }

  formatHour(hour: number) {
    return String(hour).padStart(2, '0');
  }

  formatDateHeader(date?: string) {
    if (!date) return '';
    const value = new Date(`${date}T12:00:00`);
    return new Intl.DateTimeFormat('pt-BR', {
      weekday: 'long',
      day: '2-digit',
      month: 'long',
      year: 'numeric'
    }).format(value);
  }

  formatDayNumber(date?: string) {
    if (!date) return '';
    return new Date(`${date}T12:00:00`).getDate().toString().padStart(2, '0');
  }

  formatMonthShort(date?: string) {
    if (!date) return '';
    return new Intl.DateTimeFormat('pt-BR', { month: 'short' })
      .format(new Date(`${date}T12:00:00`))
      .replace('.', '')
      .toUpperCase();
  }

  metricMinutes(type: string) {
    return this.data?.metrics.filter(x => x.type.toLowerCase() === type.toLowerCase()).reduce((s, x) => s + x.minutes, 0) ?? 0;
  }

  completedHabits() {
    return this.data?.habits.filter(x => x.completed).length ?? 0;
  }

  togglePriority(p: Priority) {
    this.api.updatePriority(p.id, { ...p, completed: !p.completed }).subscribe(() => this.load());
  }

  toggleDailyGoal(g: DailyGoal) {
    this.api.updateDailyGoal(g.id, { ...g, completed: !g.completed }).subscribe(() => this.load());
  }

  toggleHabit(h: HabitDay) {
    this.api.toggleHabit(h.id).subscribe(() => this.load());
  }

  toggleMedication(m: MedicationDay) {
    this.api.toggleMedication(m.id).subscribe(() => this.load());
  }

  saveQuickNote(content: string) {
    if (!content.trim()) return;
    this.api.createNote({ title: 'Nota rápida', content }).subscribe(() => {});
  }

  private emptyEventForm(): EventForm {
    const date = this.api.isoToday();
    return {
      title: '',
      description: '',
      eventDate: date,
      startTime: '08:00',
      endTime: '09:00',
      icon: '📌'
    };
  }

  private addHour(time: string) {
    const [hour, minute] = time.split(':').map(Number);
    return `${String((hour + 1) % 24).padStart(2, '0')}:${String(minute || 0).padStart(2, '0')}`;
  }
}
