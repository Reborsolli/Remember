import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatIconModule } from '@angular/material/icon';
import { ApiService, Medication, MedicationDay } from '../../core/api.service';

type NotificationType = 'browser' | 'whatsapp' | 'call' | 'whatsapp-call';

@Component({
  selector: 'app-medications',
  standalone: true,
  imports: [MatIconModule, FormsModule],
  templateUrl: './medications.html',
  styleUrl: './medications.scss'
})
export class Medications {
  private api = inject(ApiService);
  items: MedicationDay[] = [];
  loading = true;
  error = '';
  modalOpen = false;
  saving = false;
  readingRecipe = false;
  recipeText = '';
  recipeImage = '';
  ocrMessage = '';
  notificationPermission = typeof Notification !== 'undefined' ? Notification.permission : 'default';

  form: Medication = this.emptyForm();

  constructor() {
    this.load();
    this.requestNotificationPermission();
  }

  private emptyForm(): Medication {
    return {
      id: 0, name: '', time: '08:00', dosage: '', quantity: '1 comprimido',
      frequency: '1 vez ao dia', startDate: this.api.isoToday(), endDate: '',
      notes: '', notificationType: 'browser', active: true
    };
  }

  load() {
    this.loading = true; this.error = '';
    this.api.today(this.api.isoToday()).subscribe({
      next: dashboard => { this.items = dashboard.medications ?? []; this.loading = false; },
      error: error => { console.error(error); this.error = 'Não foi possível carregar seus medicamentos.'; this.loading = false; }
    });
  }

  openNew() {
    this.form = this.emptyForm();
    this.recipeText = ''; this.recipeImage = ''; this.ocrMessage = '';
    this.modalOpen = true;
  }

  closeModal() {
    this.modalOpen = false; this.readingRecipe = false; this.saving = false;
  }

  edit(item: MedicationDay) {
    this.form = { ...item, id: item.id, notificationType: item.notificationType ?? 'browser' };
    this.recipeText = ''; this.recipeImage = ''; this.ocrMessage = '';
    this.modalOpen = true;
  }

  async requestNotificationPermission() {
    if (typeof Notification === 'undefined') return;
    if (Notification.permission === 'default') {
      try { this.notificationPermission = await Notification.requestPermission(); }
      catch { this.notificationPermission = 'denied'; }
    }
  }

  async save() {
    if (!this.form.name.trim() || !this.form.time) return;
    this.saving = true; this.error = '';
    const payload: Partial<Medication> = {
      name: this.form.name.trim(), time: this.form.time,
      dosage: this.form.dosage?.trim(), quantity: this.form.quantity?.trim(),
      frequency: this.form.frequency?.trim(), startDate: this.form.startDate || undefined,
      endDate: this.form.endDate || undefined, notes: this.form.notes?.trim(),
      notificationType: this.form.notificationType ?? 'browser', active: true
    };
    const request = this.form.id ? this.api.updateMedication(this.form.id, payload) : this.api.createMedication(payload);
    request.subscribe({
      next: () => { this.closeModal(); this.load(); },
      error: e => { console.error(e); this.error = 'Não foi possível salvar o medicamento.'; this.saving = false; }
    });
  }

  toggle(item: MedicationDay) {
    const previous = item.taken; item.taken = !previous;
    this.api.toggleMedication(item.id).subscribe({
      error: e => { console.error(e); item.taken = previous; this.error = 'Não foi possível atualizar esta dose.'; }
    });
  }

  delete(item: Medication) {
    if (!confirm('Apagar este medicamento?')) return;
    this.api.deleteMedication(item.id).subscribe({ next: () => this.load(), error: () => this.error = 'Não foi possível apagar o medicamento.' });
  }

  async onRecipeSelected(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) return;

    this.recipeImage = URL.createObjectURL(file);
    this.readingRecipe = true;
    this.ocrMessage = 'Lendo a receita… isso pode levar alguns segundos.';
    this.error = '';

    try {
      const { createWorker } = await import('tesseract.js');
      const worker = await createWorker('por');
      const result = await worker.recognize(file);
      this.recipeText = result.data.text.trim();
      await worker.terminate();
      this.fillFromRecipeText(this.recipeText);
      this.ocrMessage = this.recipeText
        ? 'Confira os dados abaixo. A leitura da receita é uma sugestão e precisa ser confirmada por você.'
        : 'Não consegui ler o texto. Você pode preencher os campos manualmente.';
    } catch (e) {
      console.error(e);
      this.ocrMessage = 'Não consegui ler essa foto. Tente uma foto mais nítida e com boa iluminação.';
    } finally {
      this.readingRecipe = false;
    }
  }

  private fillFromRecipeText(text: string) {
    const clean = text.replace(/\s+/g, ' ').trim();
    if (!clean) return;

    const dosage = clean.match(/\b\d+(?:[,.]\d+)?\s*(?:mg|g|mcg|µg|ml|mL|mg\/ml)\b/i);
    if (dosage && !this.form.dosage) this.form.dosage = dosage[0];

    const time = clean.match(/\b(?:[01]?\d|2[0-3])[:h][0-5]\d\b/);
    if (time) this.form.time = time[0].replace('h', ':');

    const every = clean.match(/(?:a cada|de)\s+(\d+)\s*(?:h|horas)/i);
    if (every) this.form.frequency = 'A cada ' + every[1] + ' horas';

    const qty = clean.match(/\b(\d+)\s*(?:comprimido(?:s)?|cápsula(?:s)?|gotas?)\b/i);
    if (qty) this.form.quantity = qty[1] + ' ' + qty[0].split(' ').slice(1).join(' ');
  }

  formatTime(value: string) { return value?.slice(0, 5) || '--:--'; }
  trackById(_: number, item: Medication) { return item.id; }
}