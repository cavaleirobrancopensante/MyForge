// The tavern's board: a card for each table's event, which is joined, gone on with or paid out there. The events are played on the Limited pages

import { useState } from 'preact/hooks';
import { BackButton, backStep, HeadControls, PageHeader, PhoneHead, SetupHead, WAY_NAMES } from '../header';
import { Purse } from '../campaign/campaign';
import { isPortrait } from '../form';
import { artUrl, skinIconUrl } from '../images';
import { changeUi } from '../ui';
import { formatNumber, t, type TextKey } from '../text';
import type { Actions } from '../actions';
import type { Model } from '../model';
import type { TavernState, TavernTable } from '../protocol';

const COIN = 'ICO_QUEST_COINSTACK';
const TABLES: TextKey[] = ['lblWebTavernTable1', 'lblWebTavernTable2', 'lblWebTavernTable3'];

export function Tavern({ model, actions }: { model: Model; actions: Actions }) {
  const board = model.tavernState;
  const trail = [
    { label: t('lblStart'), go: () => { changeUi(u => { u.menuChoice = null; }); actions.campaignLeave(); } },
    { label: WAY_NAMES.play, go: () => { changeUi(u => { u.menuChoice = 'play'; }); actions.campaignLeave(); } },
    { label: t('lblWebTavern') },
  ];
  const purse = board && <Purse icon={COIN} n={board.gold} label={t('lblWebTavernGold')} counted />;
  return (
    <div class="tavern-page">
      {isPortrait()
        ? <PhoneHead back={backStep(trail)} title={t('lblWebTavern')} action={purse} />
        : (
          <PageHeader class="limited-head">
            <div class="head-right">
              <HeadControls />
              <BackButton trail={trail} />
            </div>
          </PageHeader>
        )}
      <SetupHead trail={trail} title={t('lblWebTavern')} sub={t('lblWebTavernSub')} aside={isPortrait() ? undefined : purse} />
      {model.error && <p class="limited-error">{model.error}</p>}
      {board ? <Board board={board} actions={actions} /> : <p class="muted pools-wait">{t('lblWebTavernReading')}</p>}
    </div>
  );
}

function Board({ board, actions }: { board: TavernState; actions: Actions }) {
  const open = board.tables.some(table => table.stage === 'OPEN');
  return (
    <>
      <div class="tv-board">
        {board.tables.map(table => <Table key={`${table.table}:${table.set}:${table.format}`} table={table} gold={board.gold} actions={actions} />)}
        {board.tables.length === 0 && <p class="muted">{t('lblWebTavernEmpty')}</p>}
      </div>
      <div class="tv-foot">
        <span class="muted">{t('lblWebTavernRecord', board.entered, board.won, board.matchWins)}</span>
        <button disabled={!open || board.gold < board.refresh} onClick={() => actions.tavern('REFRESH')}>{t('lblWebTavernRefresh', board.refresh)}</button>
      </div>
    </>
  );
}

const winsName = (wins: number, most: number): string => (wins === most ? t('lblWebTavernChampion')
  : wins === 0 ? t('lblWebTavernNoWins') : wins === 1 ? t('lblWebTavernOneWin') : t('lblWebTavernWins', wins));

function Table({ table, gold, actions }: { table: TavernTable; gold: number; actions: Actions }) {
  const format = t(table.format === 'SEALED' ? 'lblSealed' : 'lblDraft');
  const most = table.prizes.length - 1;
  const reached = table.stage === 'DONE' ? Math.min(table.wins, most) : null;
  return (
    <article class={`tv-table ${table.stage.toLowerCase()}`} data-table={table.table}>
      <div class="tv-art" style={table.art ? { backgroundImage: `url("${artUrl(table.art)}&auto=1")` } : undefined}>
        <span class="tv-name">{t(TABLES[table.table])}</span>
      </div>
      <div class="tv-what">
        <h3>{table.set}</h3>
        <span class="muted">{table.games === 1 ? t('lblWebTavernLineOne', format) : t('lblWebTavernLine', format, table.games)}</span>
      </div>
      <ol class="tv-prizes" aria-label={t('lblWebTavernPrizes')}>
        {table.prizes.map((prize, wins) => (
          <li key={wins} class={reached === wins ? 'reached' : undefined} aria-current={reached === wins ? 'true' : undefined}>
            <span>{winsName(wins, most)}</span>
            {prize ? <b><img alt="" src={skinIconUrl(COIN)} />{formatNumber(prize)}</b> : <b class="muted">{t('lblWebTavernNothing')}</b>}
          </li>
        )).reverse()}
      </ol>
      <Foot table={table} gold={gold} actions={actions} />
    </article>
  );
}

function Foot({ table, gold, actions }: { table: TavernTable; gold: number; actions: Actions }) {
  const [asking, setAsking] = useState(false);
  const act = (what: Parameters<Actions['tavern']>[0]) => () => actions.tavern(what, table.table);
  if (table.stage === 'DONE') {
    const prize = table.prizes[Math.min(table.wins, table.prizes.length - 1)];
    return <div class="tv-do"><button class="primary" onClick={act('COLLECT')}>{prize ? t('lblWebTavernCollect', formatNumber(prize)) : t('lblWebTavernClear')}</button></div>;
  }
  if (table.stage === 'JOINED') {
    return asking
      ? <div class="tv-do ask"><p>{t('lblWebTavernGiveUpAsk')}</p>
          <button onClick={() => setAsking(false)}>{t('lblWebTavernKeep')}</button><button class="danger" onClick={act('GIVE_UP')}>{t('lblWebTavernGiveUp')}</button></div>
      : <div class="tv-do"><button class="primary" onClick={act('PLAY')}>{t('lblWebTavernContinue')}</button><button onClick={() => setAsking(true)}>{t('lblWebTavernGiveUp')}</button></div>;
  }
  const payable = table.free || gold >= table.fee;
  return (
    <div class="tv-do">
      <button class="primary" disabled={!payable} onClick={act('JOIN')}>
        {table.free ? t('lblWebTavernJoinFree') : t(payable ? 'lblWebTavernJoin' : 'lblWebTavernTooDear', formatNumber(table.fee))}
      </button>
    </div>
  );
}
