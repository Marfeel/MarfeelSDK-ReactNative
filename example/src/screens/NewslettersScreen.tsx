import React, { useRef, useState } from 'react';
import {
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import {
  NewsletterError,
  Newsletters,
  type Newsletter,
} from '@marfeel/react-native-sdk';

const describeError = (error: unknown): string =>
  error instanceof NewsletterError
    ? `Error (status ${error.status ?? 'none'}): ${error.message}`
    : `Error: ${String(error)}`;

/** Lists the newsletters of the site, reads the sample of the first one and subscribes an email to it. */
export function NewslettersScreen() {
  const [email, setEmail] = useState('');
  const [result, setResult] = useState('—');
  const listed = useRef<Newsletter[]>([]);

  const run = async (pending: string, request: () => Promise<string>) => {
    setResult(pending);
    try {
      setResult(await request());
    } catch (error) {
      setResult(describeError(error));
    }
  };

  const onList = () =>
    run('Loading…', async () => {
      const list = await Newsletters.getNewsletters();
      listed.current = list;
      if (!list.length) return 'No newsletters listed';
      return list
        .map(
          (n) =>
            `${n.name} (${n.id}): ${n.state ?? 'no state'}${n.subscribersOnly ? ' [subscribers only]' : ''}`
        )
        .join('\n');
    });

  const onSample = () => {
    const first = listed.current[0];
    if (!first) return;
    run('Loading…', async () => {
      const html = await Newsletters.getSampleEdition(first.id);
      return `Sample of ${first.name}: ${html.length} characters\n${html.slice(0, 300)}`;
    });
  };

  const onSubscribe = () => {
    const first = listed.current[0];
    if (!first) return;
    run('Subscribing…', async () => {
      const results = await Newsletters.subscribe([first.id], email.trim());
      return results.map((r) => `${r.id}: ${r.status}`).join('\n');
    });
  };

  return (
    <ScrollView contentContainerStyle={styles.container}>
      <Text style={styles.help}>
        List the newsletters of the site, read the sample of the first one and
        subscribe an email to it. The state shows only when the CDP knows the
        reader.
      </Text>
      <TextInput
        style={styles.input}
        value={email}
        onChangeText={setEmail}
        placeholder="Email"
        autoCapitalize="none"
        keyboardType="email-address"
      />
      <View style={styles.row}>
        <Pressable style={styles.button} onPress={onList}>
          <Text style={styles.buttonText}>List</Text>
        </Pressable>
        <Pressable style={styles.button} onPress={onSample}>
          <Text style={styles.buttonText}>Sample</Text>
        </Pressable>
        <Pressable style={styles.button} onPress={onSubscribe}>
          <Text style={styles.buttonText}>Subscribe</Text>
        </Pressable>
      </View>
      <Text style={styles.result}>{result}</Text>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 16 },
  help: { color: '#666', marginBottom: 12 },
  input: {
    borderWidth: 1,
    borderColor: '#ccc',
    borderRadius: 6,
    padding: 10,
    marginBottom: 12,
  },
  row: { flexDirection: 'row', gap: 12, marginBottom: 12 },
  button: {
    backgroundColor: '#1A2149',
    borderRadius: 6,
    paddingVertical: 10,
    paddingHorizontal: 16,
  },
  buttonText: { color: '#fff', fontWeight: '600' },
  result: {
    backgroundColor: '#f0f0f0',
    padding: 12,
    borderRadius: 6,
    fontFamily: 'Courier',
    fontSize: 12,
  },
});
