import {Component,inject} from '@angular/core';import {ApiService,PlannerEvent} from '../../core/api.service';
@Component({selector:'app-weekly-planner',standalone:true,templateUrl:'./weekly-planner.html',styleUrl:'./weekly-planner.scss'})
export class WeeklyPlanner{api=inject(ApiService);items:PlannerEvent[]=[];constructor(){this.load()}load(){const s=new Date();const e=new Date();e.setDate(e.getDate()+7);this.api.eventRange(this.api.localIsoDate(s),this.api.localIsoDate(e)).subscribe(x=>this.items=x)}}
