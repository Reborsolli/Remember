import {Component,inject} from '@angular/core';import {ApiService,PlannerEvent} from '../../core/api.service';
@Component({selector:'app-monthly-planner',standalone:true,templateUrl:'./monthly-planner.html',styleUrl:'./monthly-planner.scss'})
export class MonthlyPlanner{api=inject(ApiService);items:PlannerEvent[]=[];constructor(){this.load()}load(){const s=new Date();const e=new Date();e.setDate(e.getDate()+30);this.api.eventRange(this.api.localIsoDate(s),this.api.localIsoDate(e)).subscribe(x=>this.items=x)}}
