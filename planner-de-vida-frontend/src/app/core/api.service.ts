import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface Dashboard {
  date: string;
  user: { name: string };
  events: PlannerEvent[];
  priorities: Priority[];
  dailyGoals: DailyGoal[];
  habits: HabitDay[];
  medications: MedicationDay[];
  metrics: MetricEntry[];
  reminders: Reminder[];
  lifeWheel: LifeWheelScore[];
}
export interface PlannerEvent { id:number; title:string; description?:string; eventDate:string; startTime?:string; endTime?:string; icon?:string; completed:boolean; }
export interface Priority { id:number; title:string; priorityDate:string; completed:boolean; }
export interface DailyGoal { id:number; title:string; goalDate:string; completed:boolean; }
export interface Habit { id:number; name:string; description?:string; active:boolean; }
export interface HabitDay extends Habit { completed:boolean; }
export interface HabitCompletion { id:number; habit:Habit; completionDate:string; }
export interface Medication { id:number; name:string; time:string; active:boolean; }
export interface MedicationDay extends Medication { taken:boolean; }
export interface Note { id:number; title:string; content:string; createdAt:string; updatedAt:string; }
export interface Goal { id:number; title:string; description?:string; dueDate?:string; progress:number; completed:boolean; }
export interface MetricEntry { id:number; type:string; minutes:number; entryDate:string; }
export interface LifeWheelScore { id:number; area:string; score:number; }
export interface Reminder { id:number; title:string; reminderDate?:string; reminderTime?:string; completed:boolean; }

@Injectable({providedIn:'root'})
export class ApiService {
  private http = inject(HttpClient);
  private base = this.resolveBaseUrl();

  private resolveBaseUrl(): string {
    if (typeof window === 'undefined') return 'http://localhost:8080/api';
    const host = window.location.hostname;
    return host === 'localhost' || host === '127.0.0.1' ? 'http://localhost:8080/api' : '/api';
  }

  today(date = this.isoToday()): Observable<Dashboard> {
    return this.http.get<Dashboard>(`${this.base}/dashboard/today`, { params: { date }});
  }
  events(date:string){ return this.http.get<PlannerEvent[]>(`${this.base}/events/day`,{params:{date}}); }
  eventRange(start:string,end:string){ return this.http.get<PlannerEvent[]>(`${this.base}/events/range`,{params:{start,end}}); }
  createEvent(v:Partial<PlannerEvent>){return this.http.post<PlannerEvent>(`${this.base}/events`,v);}
  updateEvent(id:number,v:Partial<PlannerEvent>){return this.http.put<PlannerEvent>(`${this.base}/events/${id}`,v);}
  deleteEvent(id:number){return this.http.delete<void>(`${this.base}/events/${id}`);}

  priorities(date=this.isoToday()){return this.http.get<Priority[]>(`${this.base}/priorities`,{params:{date}});}
  createPriority(v:Partial<Priority>){return this.http.post<Priority>(`${this.base}/priorities`,v);}
  updatePriority(id:number,v:Partial<Priority>){return this.http.put<Priority>(`${this.base}/priorities/${id}`,v);}

  dailyGoals(date=this.isoToday()){return this.http.get<DailyGoal[]>(`${this.base}/daily-goals`,{params:{date}});}
  createDailyGoal(v:Partial<DailyGoal>){return this.http.post<DailyGoal>(`${this.base}/daily-goals`,v);}
  updateDailyGoal(id:number,v:Partial<DailyGoal>){return this.http.put<DailyGoal>(`${this.base}/daily-goals/${id}`,v);}

  habits(){return this.http.get<Habit[]>(`${this.base}/habits`);}
  createHabit(v:Partial<Habit>){return this.http.post<Habit>(`${this.base}/habits`,v);}
  updateHabit(id:number,v:Partial<Habit>){return this.http.put<Habit>(`${this.base}/habits/${id}`,v);}
  habitCompletions(date:string){return this.http.get<HabitCompletion[]>(`${this.base}/habits/completions`,{params:{date}});}
  toggleHabit(id:number,date=this.isoToday()){return this.http.post(`${this.base}/habits/${id}/completion`,null,{params:{date}});}

  medications(){return this.http.get<Medication[]>(`${this.base}/medications`);}
  createMedication(v:Partial<Medication>){return this.http.post<Medication>(`${this.base}/medications`,v);}
  toggleMedication(id:number,date=this.isoToday()){return this.http.post(`${this.base}/medications/${id}/taken`,null,{params:{date}});}

  notes(){return this.http.get<Note[]>(`${this.base}/notes`);}
  createNote(v:Partial<Note>){return this.http.post<Note>(`${this.base}/notes`,v);}
  updateNote(id:number,v:Partial<Note>){return this.http.put<Note>(`${this.base}/notes/${id}`,v);}
  deleteNote(id:number){return this.http.delete<void>(`${this.base}/notes/${id}`);}

  goals(){return this.http.get<Goal[]>(`${this.base}/goals`);}
  createGoal(v:Partial<Goal>){return this.http.post<Goal>(`${this.base}/goals`,v);}
  updateGoal(id:number,v:Partial<Goal>){return this.http.put<Goal>(`${this.base}/goals/${id}`,v);}
  deleteGoal(id:number){return this.http.delete<void>(`${this.base}/goals/${id}`);}

  metrics(date=this.isoToday()){return this.http.get<MetricEntry[]>(`${this.base}/metrics`,{params:{date}});}
  createMetric(v:Partial<MetricEntry>){return this.http.post<MetricEntry>(`${this.base}/metrics`,v);}

  lifeWheel(){return this.http.get<LifeWheelScore[]>(`${this.base}/life-wheel`);}
  updateLifeWheel(area:string,score:number){return this.http.put<LifeWheelScore>(`${this.base}/life-wheel/${encodeURIComponent(area)}`,{score});}

  reminders(){return this.http.get<Reminder[]>(`${this.base}/reminders`);}
  createReminder(v:Partial<Reminder>){return this.http.post<Reminder>(`${this.base}/reminders`,v);}
  updateReminder(id:number,v:Partial<Reminder>){return this.http.put<Reminder>(`${this.base}/reminders/${id}`,v);}

  search(q:string){return this.http.get<{type:string,title:string,route:string}[]>(`${this.base}/search`,{params:{q}});}
  isoToday(){ const d=new Date(); return this.localIsoDate(d); }
  localIsoDate(d:Date){ const y=d.getFullYear(); const m=String(d.getMonth()+1).padStart(2,'0'); const day=String(d.getDate()).padStart(2,'0'); return `${y}-${m}-${day}`; }
}
