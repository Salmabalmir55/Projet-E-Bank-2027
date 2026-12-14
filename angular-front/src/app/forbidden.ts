import {Component} from '@angular/core';

@Component({
  selector: 'app-forbidden',
  template: `<div class="container py-5"><div class="alert alert-warning">Accès refusé: votre profil n'a pas les droits nécessaires pour cette page.</div></div>`
})
export class Forbidden {}
