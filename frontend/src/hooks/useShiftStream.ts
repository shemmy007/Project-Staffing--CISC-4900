import { useEffect, useRef, useState } from 'react';
import { Client } from '@stomp/stompjs';
import type { ShiftTickPayload } from '../types/shift';

const WS_URL = 'ws://localhost:8080/ws';

export function useShiftStream(onTick: (payload: ShiftTickPayload) => void) {
  const [connected, setConnected] = useState(false);
  const onTickRef = useRef(onTick);

  useEffect(() => {
    onTickRef.current = onTick;
  }, [onTick]);

  useEffect(() => {
    const client = new Client({
      brokerURL: WS_URL,
      reconnectDelay: 2000,
      onConnect: () => {
        setConnected(true);
        client.subscribe('/topic/shifts/active', (message) => {
          const payload = JSON.parse(message.body) as ShiftTickPayload;
          onTickRef.current(payload);
        });
      },
      onDisconnect: () => setConnected(false),
      onWebSocketClose: () => setConnected(false),
    });

    client.activate();

    return () => {
      client.deactivate();
    };
  }, []);

  return { connected };
}
