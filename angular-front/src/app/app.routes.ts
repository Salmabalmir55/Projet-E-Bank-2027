import { Routes } from '@angular/router';
import {Accounts} from './accounts/accounts';
import {BotUi} from './bot-ui/bot-ui';
import {CreditNew} from './credits/credit-new';
import {CreditMine} from './credits/credit-mine';
import {Forbidden} from './forbidden';
import {roleGuard} from './auth/role-guard';

export const routes: Routes = [
  {path : "accounts", component : Accounts},
  {path : "bot", component : BotUi},
  {path : "credits/new", component : CreditNew, canActivate: [roleGuard], data: {role: 'CLIENT'}},
  {path : "credits/mine", component : CreditMine, canActivate: [roleGuard], data: {role: 'CLIENT'}},
  {path : "forbidden", component : Forbidden}
];
