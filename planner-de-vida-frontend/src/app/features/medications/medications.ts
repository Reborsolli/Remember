import { Component, inject } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { ApiService, Medication, MedicationDay } from '../../core/api.service';

@Component({
  selector: 'app-medications',
  standalone: true,
  imports: [MatIconModule],
  templateUrl: './medications.html',
  styleUrl: './medications.scss'
})
export class Medications {
  private api = inject(ApiService);

  items: MedicationDay[] = [];
  loading = true;
  error = '';

  constructor() {
    this.load();
  }

  load() {
    this.loading = true;
    this.error = '';

    this.api.today(this.api.isoToday()).subscribe({
      next: dashboard => {
        this.items = dashboard.medications ?? [];
        this.loading = false;
      },
      error: error => {
        console.error('Erro ao carregar medicamentos:', error);
        this.error = 'Não foi possível carregar seus medicamentos.';
        this.loading = false;
      }
    });
  }

  add() {
    const name = prompt('Nome do medicamento:');
    if (!name?.trim()) return;

    const time = prompt('Horário (ex.: 08:00):', '08:00') || '08:00';

    this.api.createMedication({
      name: name.trim(),
      time: time.trim(),
      active: true
    }).subscribe({
      next: () => this.load(),
      error: error => {
        console.error('Erro ao criar medicamento:', error);
        this.error = 'Não foi possível cadastrar o medicamento.';
      }
    });
  }

  toggle(item: MedicationDay) {
    const previous = item.taken;
    item.taken = !previous;

    this.api.toggleMedication(item.id).subscribe({
      error: error => {
        console.error('Erro ao atualizar medicamento:', error);
        item.taken = previous;
        this.error = 'Não foi possível atualizar este medicamento.';
      }
    });
  }

  formatTime(value: string) {
    return value?.slice(0, 5) || '--:--';
  }

  trackById(_: number, item: Medication) {
    return item.id;
  }
}
