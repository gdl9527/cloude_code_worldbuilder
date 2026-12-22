import { useSearchParams } from 'react-router-dom';
import { Tabs, TabsList, TabsTrigger } from '../../components/ui/tabs';
import { RelationshipGraph } from '../relationships/RelationshipGraph';
import { TimelineDrawer } from './TimelineDrawer';

interface RightDrawerProps {
  worldId: number;
  maps: { id: number; name: string }[];
  characters: { id: number; name: string; avatarId: number | null }[];
}

/** Right side drawer with two tabs: 时间线 and 人物关系 (shared-event network). */
export function RightDrawer({ worldId, maps, characters }: RightDrawerProps) {
  const [searchParams, setSearchParams] = useSearchParams();
  const panel = searchParams.get('panel');
  const value = panel === 'relationships' ? 'relationships' : 'timeline';

  function setPanel(next: string) {
    const params = new URLSearchParams(searchParams);
    params.set('panel', next);
    setSearchParams(params, { replace: true });
  }

  return (
    <aside className="flex h-full w-80 shrink-0 flex-col border-l border-zinc-800 bg-zinc-950">
      <div className="border-b border-zinc-800 p-2">
        <Tabs value={value} onValueChange={setPanel}>
          <TabsList className="w-full">
            <TabsTrigger value="timeline">时间线</TabsTrigger>
            <TabsTrigger value="relationships">人物关系</TabsTrigger>
          </TabsList>
        </Tabs>
      </div>
      {value === 'timeline' ? (
        <TimelineDrawer worldId={worldId} maps={maps} characters={characters} />
      ) : (
        <div className="flex-1 overflow-y-auto p-3">
          <RelationshipGraph worldId={worldId} />
        </div>
      )}
    </aside>
  );
}
