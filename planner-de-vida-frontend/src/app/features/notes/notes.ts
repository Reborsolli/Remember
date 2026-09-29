import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, Note } from '../../core/api.service';

interface NoteFolder {
  id: string;
  name: string;
}

@Component({
  selector: 'app-notes',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './notes.html',
  styleUrl: './notes.scss'
})
export class Notes {
  api = inject(ApiService);
  items: Note[] = [];

  folders: NoteFolder[] = [];
  selectedFolderId: string | null = null;

  modal: 'folder' | 'note' | null = null;
  modalTitle = '';
  modalContent = '';

  private readonly foldersKey = 'remember-note-folders';
  private readonly noteFoldersKey = 'remember-note-folder-map';

  constructor() {
    this.loadFolders();
    this.load();
  }

  get selectedFolder(): NoteFolder | null {
    return this.folders.find(folder => folder.id === this.selectedFolderId) ?? null;
  }

  get folderNotes(): Note[] {
    if (!this.selectedFolderId) return [];
    return this.items.filter(note => this.folderIdFor(note.id) === this.selectedFolderId);
  }

  get uncategorizedCount(): number {
    return this.items.filter(note => !this.folderIdFor(note.id)).length;
  }

  load() {
    this.api.notes().subscribe({
      next: notes => this.items = notes ?? []
    });
  }

  loadFolders() {
    if (typeof window === 'undefined') return;

    try {
      const saved = JSON.parse(window.localStorage.getItem(this.foldersKey) ?? '[]');
      this.folders = Array.isArray(saved) ? saved : [];
    } catch {
      this.folders = [];
    }

    if (!this.folders.length) {
      this.folders = [{ id: 'geral', name: 'Geral' }];
      this.saveFolders();
    }

    if (!this.selectedFolderId) {
      this.selectedFolderId = this.folders[0].id;
    }
  }

  saveFolders() {
    if (typeof window !== 'undefined') {
      window.localStorage.setItem(this.foldersKey, JSON.stringify(this.folders));
    }
  }

  private noteFolderMap(): Record<string, string> {
    if (typeof window === 'undefined') return {};

    try {
      const saved = JSON.parse(window.localStorage.getItem(this.noteFoldersKey) ?? '{}');
      return saved && typeof saved === 'object' ? saved : {};
    } catch {
      return {};
    }
  }

  private saveNoteFolderMap(map: Record<string, string>) {
    if (typeof window !== 'undefined') {
      window.localStorage.setItem(this.noteFoldersKey, JSON.stringify(map));
    }
  }

  folderIdFor(noteId: number): string | null {
    const map = this.noteFolderMap();
    return map[String(noteId)] ?? null;
  }

  folderCount(folderId: string): number {
    return this.items.filter(note => this.folderIdFor(note.id) === folderId).length;
  }

  selectFolder(folderId: string) {
    this.selectedFolderId = folderId;
  }

  backToFolders() {
    this.selectedFolderId = null;
  }

  addFolder() {
    this.modal = 'folder';
    this.modalTitle = '';
    this.modalContent = '';
  }

  add() {
    if (!this.selectedFolderId) return;

    this.modal = 'note';
    this.modalTitle = '';
    this.modalContent = '';
  }

  closeModal() {
    this.modal = null;
    this.modalTitle = '';
    this.modalContent = '';
  }

  saveModal() {
    const title = this.modalTitle.trim();
    if (!title) return;

    if (this.modal === 'folder') {
      const folder: NoteFolder = {
        id: 'folder-' + Date.now(),
        name: title
      };

      this.folders = [...this.folders, folder];
      this.saveFolders();
      this.selectedFolderId = folder.id;
      this.closeModal();
      return;
    }

    if (this.modal === 'note' && this.selectedFolderId) {
      this.api.createNote({
        title,
        content: this.modalContent.trim()
      }).subscribe({
        next: note => {
          const map = this.noteFolderMap();
          map[String(note.id)] = this.selectedFolderId!;
          this.saveNoteFolderMap(map);
          this.load();
          this.closeModal();
        }
      });
    }
  }

  moveNote(note: Note) {
    if (!this.folders.length) return;

    const names = this.folders
      .map((folder, index) => `${index + 1}. ${folder.name}`)
      .join('\n');

    const choice = prompt(`Mover "${note.title}" para qual pasta?\n\n${names}`);
    const index = Number(choice) - 1;

    if (!Number.isInteger(index) || index < 0 || index >= this.folders.length) return;

    const map = this.noteFolderMap();
    map[String(note.id)] = this.folders[index].id;
    this.saveNoteFolderMap(map);
  }

  trackFolder(folder: NoteFolder) {
    return folder.id;
  }

  trackNote(note: Note) {
    return note.id;
  }
}
