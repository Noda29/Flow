import { Pencil, Trash2, UserMinus, UserPlus } from 'lucide-react'
import { useState } from 'react'
import {
  getAdminGroupsQueryKey,
  useAdminGroups,
  useAssignCurator,
  useCreateGroup,
  useDeleteGroup,
  useRemoveCurator,
  useRename,
} from '@/api/generated/admin-groups/admin-groups'
import type { GroupResponse } from '@/api/generated/model'
import { EmptyState, QueryState } from '@/components/states'
import { Button } from '@/components/ui/button'
import { Card, CardHeader } from '@/components/ui/card'
import { FormError, TextField } from './admin-ui'
import { ALL, confirmDelete, useInvalidate } from './admin-utils'
import { useI18n } from '@/i18n/use-i18n'

export function GroupsSection() {
  const { t } = useI18n()
  const query = useAdminGroups(ALL)
  const invalidate = useInvalidate()
  const refresh = () => invalidate(getAdminGroupsQueryKey())

  return (
    <div className="flex flex-col gap-5">
      <CreateGroupForm onDone={refresh} />
      <Card>
        <CardHeader title={t('admin.groups.title')} />
        <QueryState
          query={query}
          isEmpty={(d) => !d.items?.length}
          empty={<EmptyState title={t('admin.groups.empty')} description={t('admin.groups.emptyHint')} />}
        >
          {(d) => (
            <ul className="flex flex-col divide-y divide-border">
              {d.items?.map((g) => <GroupRow key={g.id} group={g} onChanged={refresh} />)}
            </ul>
          )}
        </QueryState>
      </Card>
    </div>
  )
}

function CreateGroupForm({ onDone }: { onDone: () => void }) {
  const { t } = useI18n()
  const [code, setCode] = useState('')
  const create = useCreateGroup()
  return (
    <Card>
      <CardHeader title={t('admin.groups.new')} />
      <form
        className="flex flex-col gap-3"
        onSubmit={(e) => {
          e.preventDefault()
          create.mutate(
            { data: { code: code.trim() } },
            {
              onSuccess: () => {
                setCode('')
                onDone()
              },
            },
          )
        }}
      >
        <TextField label={t('admin.groups.code')} placeholder="D-23-2" value={code} onValueChange={setCode} required />
        <FormError error={create.error} />
        <Button type="submit" disabled={create.isPending || !code.trim()} className="self-start">
          {t('admin.groups.create')}
        </Button>
      </form>
    </Card>
  )
}

function GroupRow({ group, onChanged }: { group: GroupResponse; onChanged: () => void }) {
  const { t } = useI18n()
  const groupId = group.id!
  const [editing, setEditing] = useState(false)
  const [code, setCode] = useState(group.code ?? '')
  const [curatorId, setCuratorId] = useState('')
  const rename = useRename()
  const remove = useDeleteGroup()
  const assign = useAssignCurator()
  const unassign = useRemoveCurator()
  const error = rename.error ?? remove.error ?? assign.error ?? unassign.error

  return (
    <li className="flex flex-col gap-2 py-3">
      <div className="flex flex-wrap items-center gap-2">
        {editing ? (
          <form
            className="flex flex-1 items-end gap-2"
            onSubmit={(e) => {
              e.preventDefault()
              rename.mutate(
                { groupId, data: { code: code.trim() } },
                {
                  onSuccess: () => {
                    setEditing(false)
                    onChanged()
                  },
                },
              )
            }}
          >
            <TextField label={t('admin.groups.code')} value={code} onValueChange={setCode} className="flex-1" required />
            <Button type="submit" size="sm" disabled={rename.isPending}>
              {t('action.save')}
            </Button>
          </form>
        ) : (
          <>
            <span className="flex-1 font-semibold">{group.code}</span>
            <span className="text-sm text-muted-foreground">
              {group.curatorId ? t('admin.groups.curator', { id: group.curatorId }) : t('admin.groups.noCurator')}
            </span>
            <Button variant="ghost" size="icon" aria-label={t('admin.groups.rename', { name: group.code ?? '' })} onClick={() => setEditing(true)}>
              <Pencil className="size-4" />
            </Button>
            <Button
              variant="ghost"
              size="icon"
              aria-label={t('admin.groups.delete', { name: group.code ?? '' })}
              onClick={() => confirmDelete(t('admin.groups.what', { name: group.code ?? '' })) && remove.mutate({ groupId }, { onSuccess: onChanged })}
            >
              <Trash2 className="size-4" />
            </Button>
          </>
        )}
      </div>
      <form
        className="flex flex-wrap items-end gap-2"
        onSubmit={(e) => {
          e.preventDefault()
          assign.mutate(
            { groupId, data: { curatorId: Number(curatorId) } },
            {
              onSuccess: () => {
                setCuratorId('')
                onChanged()
              },
            },
          )
        }}
      >
        <TextField
          label={t('admin.groups.curatorId', { name: group.code ?? '' })}
          type="number"
          min={1}
          value={curatorId}
          onValueChange={setCuratorId}
          className="w-48"
        />
        <Button type="submit" variant="soft" size="sm" disabled={!curatorId || assign.isPending} className="mb-2">
          <UserPlus className="size-4" /> {t('admin.groups.assign')}
        </Button>
        {group.curatorId && (
          <Button
            variant="outline"
            size="sm"
            className="mb-2"
            disabled={unassign.isPending}
            onClick={() => unassign.mutate({ groupId }, { onSuccess: onChanged })}
          >
            <UserMinus className="size-4" /> {t('admin.groups.unassign')}
          </Button>
        )}
      </form>
      <FormError error={error} />
    </li>
  )
}
