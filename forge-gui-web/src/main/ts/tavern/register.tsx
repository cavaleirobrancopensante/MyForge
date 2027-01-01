import { registerMode } from '../campaign/modes';
import { Tavern } from './tavern';
import type { TavernAct, TavernState } from '../protocol';

declare module '../model' {
  interface Model {
    tavernState: TavernState | null;
  }
}

interface TavernActions {
  /** Does something at a table. The answer is the whole board, or the Limited page of the event that was joined. */
  tavern(act: TavernAct, table?: number): void;
}

declare module '../actions' {
  interface Actions extends TavernActions {}
}

// A tankard
const ICON = <><path d="M12 16h20v22a3 3 0 0 1-3 3H15a3 3 0 0 1-3-3z" /><path d="M32 21h4a4 4 0 0 1 4 4v5a4 4 0 0 1-4 4h-4" /><path d="M18 23v12M26 23v12" /><path d="M11 16c-2-5 3-8 6-6 2-4 9-4 11 0 4-1 7 2 5 6" /></>;

registerMode({
  mode: 'tavern',
  fields: () => ({ tavernState: null }),
  hello: (model, msg) => {
    if (msg.campaign !== 'tavern') model.tavernState = null;
  },
  stored: ['tavernState'],
  actions: (send, model): TavernActions => ({
    tavern: (act, table = 0) => {
      model.error = null;
      send({ t: 'tavernDo', act, table });
    },
  }),
  Page: Tavern,
  tile: { icon: ICON, art: 'c:Prosperous Innkeeper|AFR|1', name: 'lblWebTavern', blurb: 'lblWebTavernBlurb' },
});
